package com.example.qi.module.auth.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.qi.common.BusinessException;
import com.example.qi.module.auth.dto.LoginRequest;
import com.example.qi.module.auth.dto.LoginResponse;
import com.example.qi.module.auth.entity.AdminUser;
import com.example.qi.module.auth.mapper.AdminUserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 管理员认证（ADM-01）：账号密码登录、退出、当前操作人获取。
 * 操作管理员从登录会话获取，发布记录不允许手工填写（7.14）。
 * 登录成功/失败与退出输出审计日志。
 * 登录失败频控（P2 上线整改）：内存计数实现，同一账号短时间多次失败后临时锁定，
 * 防止无限制暴力尝试。单实例演示口径够用；多实例部署需换集中式存储（如 Redis）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final AdminUserMapper adminUserMapper;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    /** 窗口内最大失败次数 */
    private static final int MAX_LOGIN_FAILS = 5;
    /** 失败计数窗口（毫秒）：窗口内累计，超窗重置 */
    private static final long FAIL_WINDOW_MS = 10 * 60 * 1000L;
    /** 触发上限后的锁定时长（毫秒） */
    private static final long LOCK_MS = 10 * 60 * 1000L;

    private final Map<String, LoginFailState> loginFails = new ConcurrentHashMap<>();

    private static class LoginFailState {
        int count;
        long windowStart;
        long lockedUntil;
    }

    /** 发布记录等场景使用的操作人信息 */
    public record Operator(long id, String name) {
    }

    public LoginResponse login(LoginRequest request) {
        String username = request.getUsername() == null ? "" : request.getUsername();
        checkLoginLocked(username);
        AdminUser user = adminUserMapper.selectOne(
                Wrappers.<AdminUser>lambdaQuery().eq(AdminUser::getUsername, request.getUsername()));
        // 账号不存在与密码错误统一提示，避免暴露账号是否存在
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            recordLoginFail(username);
            log.warn("登录失败：账号不存在或密码错误 username={}", request.getUsername());
            throw new BusinessException("账号或密码错误");
        }
        loginFails.remove(username);
        StpUtil.login(user.getId());
        StpUtil.getSession().set("adminId", user.getId());
        StpUtil.getSession().set("displayName", user.getDisplayName());
        StpUtil.getSession().set("role", user.getRole() == null ? 0 : user.getRole());
        log.info("管理员登录成功：adminId={} displayName={}", user.getId(), user.getDisplayName());

        LoginResponse resp = new LoginResponse();
        resp.setToken(StpUtil.getTokenValue());
        resp.setDisplayName(user.getDisplayName());
        resp.setRole(user.getRole() == null ? 0 : user.getRole());
        return resp;
    }

    /** 锁定校验：达到失败上限后，锁定期内的登录请求直接拒绝（不比对密码） */
    private void checkLoginLocked(String username) {
        LoginFailState state = loginFails.get(username);
        if (state == null || state.lockedUntil <= 0) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now < state.lockedUntil) {
            long minutes = Math.max(1, (state.lockedUntil - now) / 60000);
            throw new BusinessException("失败次数过多，账号已临时锁定，请约 " + minutes + " 分钟后再试");
        }
        loginFails.remove(username); // 锁定已过期，重新计数
    }

    /** 失败计数：窗口内累计到上限即锁定；窗口过期则重新计数 */
    private void recordLoginFail(String username) {
        long now = System.currentTimeMillis();
        LoginFailState state = loginFails.compute(username, (k, existing) -> {
            LoginFailState s = (existing == null || now - existing.windowStart > FAIL_WINDOW_MS)
                    ? new LoginFailState() : existing;
            if (s.count == 0) {
                s.windowStart = now;
            }
            s.count++;
            if (s.count >= MAX_LOGIN_FAILS) {
                s.lockedUntil = now + LOCK_MS;
            }
            return s;
        });
        if (state != null && state.lockedUntil > 0 && state.count == MAX_LOGIN_FAILS) {
            log.warn("登录失败次数达到上限，临时锁定 10 分钟 username={}", username);
        }
    }

    public void logout() {
        long adminId = StpUtil.getLoginIdAsLong();
        StpUtil.logout();
        log.info("管理员退出登录：adminId={}", adminId);
    }

    public Operator currentOperator() {
        StpUtil.checkLogin();
        long id = StpUtil.getLoginIdAsLong();
        String name = (String) StpUtil.getSession().get("displayName");
        return new Operator(id, name == null ? "未知管理员" : name);
    }

    /**
     * 当前登录管理员的完整信息（每次查库）。
     * 用库里的最新角色判断权限，避免账号被改角色/删除后旧会话仍按旧权限操作。
     */
    public AdminUser currentAdmin() {
        StpUtil.checkLogin();
        AdminUser user = adminUserMapper.selectById(StpUtil.getLoginIdAsLong());
        if (user == null) {
            throw new BusinessException(401, "账号不存在或已被删除");
        }
        return user;
    }

    /** 超管校验：管理员账号维护接口统一调用，普通管理员直接 403 */
    public AdminUser requireSuperAdmin() {
        AdminUser user = currentAdmin();
        if (user.getRole() == null || user.getRole() != 1) {
            throw new BusinessException(403, "仅超级管理员可执行该操作");
        }
        return user;
    }

    /** 修改自己的密码：先校验原密码，成功后当前会话保持登录 */
    public void changeOwnPassword(String oldPassword, String newPassword) {
        AdminUser user = currentAdmin();
        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new BusinessException("原密码不正确");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        adminUserMapper.updateById(user);
        log.info("管理员修改密码：adminId={} username={}", user.getId(), user.getUsername());
    }
}
