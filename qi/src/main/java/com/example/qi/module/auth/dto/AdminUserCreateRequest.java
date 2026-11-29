package com.example.qi.module.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 新增管理员账号（仅超级管理员）。
 */
@Data
public class AdminUserCreateRequest {

    @NotBlank(message = "账号不能为空")
    @Size(max = 50, message = "账号长度不能超过 50 位")
    private String username;

    @NotBlank(message = "初始密码不能为空")
    @Size(min = 6, max = 32, message = "密码长度需为 6-32 位")
    private String password;

    @NotBlank(message = "显示名称不能为空")
    @Size(max = 50, message = "显示名称长度不能超过 50 位")
    private String displayName;

    /** 角色：0 普通管理员（默认）/ 1 超级管理员 */
    private Integer role;
}
