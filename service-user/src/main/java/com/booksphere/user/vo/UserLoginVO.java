package com.booksphere.user.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 用户登录 VO — 登录成功后返回给前端的数据
 * 包含 Token、用户基本信息（剔除 password 等敏感字段）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserLoginVO {
    private Long id;
    private String username;
    private String nickname;
    private String avatar;
    private String token;         // JWT 令牌
    private Long tokenExpireIn;   // 过期时间（毫秒）
}
