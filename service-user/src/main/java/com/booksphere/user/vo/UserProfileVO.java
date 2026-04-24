package com.booksphere.user.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 用户个人信息 VO — 返回给前端的用户信息
 * 剔除 password、is_deleted 等敏感字段
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserProfileVO {
    private Long id;
    private String username;
    private String nickname;
    private String avatar;
    private String bio;
    private String phone;
    private Integer status;
    private LocalDateTime createTime;
}
