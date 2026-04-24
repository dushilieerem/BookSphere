package com.booksphere.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 用户实体 — 与 t_user 表一一对应
 * 包含敏感字段（password），严禁直接返回给前端
 */
@Data
@TableName("t_user")
public class User {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 用户名（唯一） */
    private String username;

    /** 手机号（唯一，支持手机号登录） */
    private String phone;

    /** 邮箱（可选） */
    private String email;

    /** 加密密码（BCrypt 密文） */
    @TableField(select = false)
    private String password;

    /** 昵称 */
    private String nickname;

    /** 头像 URL（MinIO 地址） */
    private String avatar;

    /** 个人简介 */
    private String bio;

    /** 账号状态：0-正常，1-封禁 */
    private Integer status;

    /** 逻辑删除标识 */
    @TableLogic
    private Integer isDeleted;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}