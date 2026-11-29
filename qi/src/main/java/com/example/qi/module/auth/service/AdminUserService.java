package com.example.qi.module.auth.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.qi.common.BusinessException;
import com.example.qi.module.auth.dto.AdminUserCreateRequest;
import com.example.qi.module.auth.dto.AdminUserUpdateRequest;
import com.example.qi.module.auth.entity.AdminUser;
import com.example.qi.module.auth.mapper.AdminUserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理员账号维护（仅超级管理员可用）。
 * 安全约束：不能删除/降级自己，至少保留一个超级管理员，账号名唯一，密码统一 BCrypt 入库。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminUserService {

    private final AdminUserMapper adminUserMapper;
    private final AuthService authService;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    /** 列表展示对象：只暴露必要字段，绝不返回密码哈希 */
    public record AdminUserVO(Long id, String username, String displayName, Integer role,
                              LocalDateTime createTime, boolean current) {
    }

    /** 管理员列表；current 标记当前登录账号，前端据此禁用“删除自己” */
    public List<AdminUserVO> list() {
        authService.requireSuperAdmin();
        long currentId = StpUtil.getLoginIdAsLong();
        return adminUserMapper.selectList(Wrappers.<AdminUser>lambdaQuery().orderByAsc(AdminUser::getId))
                .stream()
                .map(user -> new AdminUserVO(
                        user.getId(),
                        user.getUsername(),
                        user.getDisplayName(),
                        user.getRole() == null ? 0 : user.getRole(),
                        user.getCreateTime(),
                        user.getId() == currentId))
                .toList();
    }

    /** 新增管理员：账号唯一，初始密码 BCrypt 加密 */
    public Long create(AdminUserCreateRequest request) {
        authService.requireSuperAdmin();
        String username = request.getUsername().trim();
        ensureUsernameAvailable(username, null);

        AdminUser user = new AdminUser();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setDisplayName(request.getDisplayName().trim());
        user.setRole(normalizeRole(request.getRole()));
        try {
            adminUserMapper.insert(user);
        } catch (DuplicateKeyException e) {
            // 逻辑删除的账号仍占用唯一索引，这里兜底成可读提示
            throw new BusinessException("账号已存在");
        }
        log.info("新增管理员：id={} username={} role={}", user.getId(), username, user.getRole());
        return user.getId();
    }

    /** 编辑账号、显示名称与角色 */
    public void update(Long id, AdminUserUpdateRequest request) {
        AdminUser operator = authService.requireSuperAdmin();
        AdminUser user = requireUser(id);
        String username = request.getUsername().trim();
        ensureUsernameAvailable(username, id);
        int role = normalizeRole(request.getRole());

        if (user.getId().equals(operator.getId()) && role != 1) {
            throw new BusinessException("不能把自己降级为普通管理员");
        }
        if (isSuperAdmin(user) && role != 1 && countSuperAdmins() <= 1) {
            throw new BusinessException("至少保留一个超级管理员");
        }

        user.setUsername(username);
        user.setDisplayName(request.getDisplayName().trim());
        user.setRole(role);
        try {
            adminUserMapper.updateById(user);
        } catch (DuplicateKeyException e) {
            throw new BusinessException("账号已存在");
        }
        log.info("修改管理员：id={} username={} role={}", id, username, role);
    }

    /** 重置密码：改他人密码后强制其所有会话下线；改自己则保留当前登录 */
    public void resetPassword(Long id, String newPassword) {
        authService.requireSuperAdmin();
        AdminUser user = requireUser(id);
        user.setPassword(passwordEncoder.encode(newPassword));
        adminUserMapper.updateById(user);
        if (!user.getId().equals(StpUtil.getLoginIdAsLong())) {
            StpUtil.logout(user.getId());
        }
        log.info("重置管理员密码：id={} username={}", user.getId(), user.getUsername());
    }

    /** 删除管理员（逻辑删除）：不能删自己，也不能删掉最后一个超级管理员 */
    public void remove(Long id) {
        AdminUser operator = authService.requireSuperAdmin();
        if (id.equals(operator.getId())) {
            throw new BusinessException("不能删除当前登录的账号");
        }
        AdminUser user = requireUser(id);
        if (isSuperAdmin(user) && countSuperAdmins() <= 1) {
            throw new BusinessException("至少保留一个超级管理员");
        }
        adminUserMapper.deleteById(id);
        log.info("删除管理员：id={} username={}", id, user.getUsername());
    }

    private AdminUser requireUser(Long id) {
        AdminUser user = adminUserMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(404, "管理员不存在");
        }
        return user;
    }

    /** 账号名唯一校验（excludeId 用于编辑时排除自身） */
    private void ensureUsernameAvailable(String username, Long excludeId) {
        Long count = adminUserMapper.selectCount(Wrappers.<AdminUser>lambdaQuery()
                .eq(AdminUser::getUsername, username)
                .ne(excludeId != null, AdminUser::getId, excludeId));
        if (count != null && count > 0) {
            throw new BusinessException("账号已存在");
        }
    }

    private boolean isSuperAdmin(AdminUser user) {
        return user.getRole() != null && user.getRole() == 1;
    }

    private long countSuperAdmins() {
        Long count = adminUserMapper.selectCount(
                Wrappers.<AdminUser>lambdaQuery().eq(AdminUser::getRole, 1));
        return count == null ? 0 : count;
    }

    /** 只接受 0/1，空值按普通管理员处理 */
    private int normalizeRole(Integer role) {
        return role != null && role == 1 ? 1 : 0;
    }
}
