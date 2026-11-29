package com.example.qi.module.auth.controller;

import com.example.qi.common.Result;
import com.example.qi.module.auth.dto.AdminUserCreateRequest;
import com.example.qi.module.auth.dto.AdminUserResetPasswordRequest;
import com.example.qi.module.auth.dto.AdminUserUpdateRequest;
import com.example.qi.module.auth.service.AdminUserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理员账号维护接口（列表/新增/编辑/重置密码/删除）。
 * 登录校验由 SaTokenConfig 统一拦截，角色校验在 Service 层完成（仅超级管理员）。
 */
@RestController
@RequestMapping("/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminUserService adminUserService;

    @GetMapping
    public Result<List<AdminUserService.AdminUserVO>> list() {
        return Result.ok(adminUserService.list());
    }

    @PostMapping
    public Result<Long> create(@Valid @RequestBody AdminUserCreateRequest request) {
        return Result.ok(adminUserService.create(request));
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody AdminUserUpdateRequest request) {
        adminUserService.update(id, request);
        return Result.ok();
    }

    @PutMapping("/{id}/password")
    public Result<Void> resetPassword(@PathVariable Long id,
                                      @Valid @RequestBody AdminUserResetPasswordRequest request) {
        adminUserService.resetPassword(id, request.getPassword());
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    public Result<Void> remove(@PathVariable Long id) {
        adminUserService.remove(id);
        return Result.ok();
    }
}
