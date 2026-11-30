package com.example.qi.module.auth.controller;

import com.example.qi.common.Result;
import com.example.qi.module.auth.dto.ChangePasswordRequest;
import com.example.qi.module.auth.dto.LoginRequest;
import com.example.qi.module.auth.dto.LoginResponse;
import com.example.qi.module.auth.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/auth")
@RequiredArgsConstructor
public class AdminAuthController {

    private final AuthService authService;

    /**
     * 登录（SaTokenConfig 中排除拦截）。
     * 传入来源地址仅用于失败计数，按「账号 + 地址」组合锁定，避免恶意锁定他人账号；
     * 这里只取 TCP 对端地址、不解析可伪造的 X-Forwarded-For。
     */
    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request,
                                       HttpServletRequest httpRequest) {
        return Result.ok(authService.login(request, httpRequest.getRemoteAddr()));
    }

    @PostMapping("/logout")
    public Result<Void> logout() {
        authService.logout();
        return Result.ok();
    }

    @GetMapping("/me")
    public Result<String> me() {
        return Result.ok(authService.currentOperator().name());
    }

    /** 修改自己的登录密码（所有管理员可用，需校验原密码） */
    @PutMapping("/password")
    public Result<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        authService.changeOwnPassword(request.getOldPassword(), request.getNewPassword());
        return Result.ok();
    }
}
