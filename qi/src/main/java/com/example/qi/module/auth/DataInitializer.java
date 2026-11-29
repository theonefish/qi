package com.example.qi.module.auth;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.qi.module.auth.entity.AdminUser;
import com.example.qi.module.auth.mapper.AdminUserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * 启动初始化：admin_user 为空时创建初始管理员，密码 BCrypt 哈希入库（7.1）。
 * 初始账密可通过配置外置（P2 上线整改）：
 * application.yml 的 app.admin.initial-username / initial-password，
 * 或环境变量 APP_ADMIN_INITIAL_USERNAME / APP_ADMIN_INITIAL_PASSWORD；
 * 未配置时回落 admin / admin123，并在日志中显著提醒修改密码。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements ApplicationRunner {

    private final AdminUserMapper adminUserMapper;

    @Value("${app.admin.initial-username:admin}")
    private String initialUsername;

    @Value("${app.admin.initial-password:admin123}")
    private String initialPassword;

    @Override
    public void run(ApplicationArguments args) {
        Long count = adminUserMapper.selectCount(
                Wrappers.<AdminUser>lambdaQuery().eq(AdminUser::getUsername, initialUsername));
        if (count != null && count > 0) {
            return;
        }
        AdminUser admin = new AdminUser();
        admin.setUsername(initialUsername);
        admin.setPassword(new BCryptPasswordEncoder().encode(initialPassword));
        admin.setDisplayName("管理员");
        // 首个账号默认超级管理员，否则初始化后无人能维护其他账号
        admin.setRole(1);
        adminUserMapper.insert(admin);
        if (isDefaultCredential()) {
            log.warn("已初始化默认管理员账号 {} / {}（弱口令默认值）——"
                    + "正式使用前请立即在「管理员账号」页修改密码，"
                    + "或通过环境变量 APP_ADMIN_INITIAL_PASSWORD 预先指定强密码", initialUsername, initialPassword);
        } else {
            log.info("已初始化管理员账号 {}（密码来自外部配置，不写入日志）", initialUsername);
        }
    }

    /** 是否仍为内置默认口令：是则在日志里显著提醒 */
    private boolean isDefaultCredential() {
        return "admin".equals(initialUsername) && "admin123".equals(initialPassword);
    }
}
