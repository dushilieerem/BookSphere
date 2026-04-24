package com.booksphere.user.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 用户登录 DTO — 接收前端登录请求参数
 * 支持手机号或用户名 + 密码登录
 */
@Data
public class UserLoginDTO {

    @NotBlank(message = "账号不能为空")
    private String account;   // 手机号 或 用户名

    @NotBlank(message = "密码不能为空")
    private String password;
}
