package com.example.qi.module.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 编辑管理员账号与显示名称（密码走单独的重置接口）。
 */
@Data
public class AdminUserUpdateRequest {

    @NotBlank(message = "账号不能为空")
    @Size(max = 50, message = "账号长度不能超过 50 位")
    private String username;

    @NotBlank(message = "显示名称不能为空")
    @Size(max = 50, message = "显示名称长度不能超过 50 位")
    private String displayName;

    /** 角色：0 普通管理员 / 1 超级管理员 */
    private Integer role;
}
