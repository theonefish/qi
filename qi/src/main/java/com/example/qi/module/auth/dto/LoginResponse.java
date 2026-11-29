package com.example.qi.module.auth.dto;

import lombok.Data;

@Data
public class LoginResponse {

    /** Sa-Token 令牌，前端后续请求放在 Authorization 头 */
    private String token;

    private String displayName;

    /** 角色：0 普通管理员 / 1 超级管理员，前端据此控制菜单入口 */
    private Integer role;
}
