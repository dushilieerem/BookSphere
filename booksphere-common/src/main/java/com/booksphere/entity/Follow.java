package com.booksphere.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 关注关系实体
 * 对应 t_follow 表
 */
@Data
@TableName("t_follow")
public class Follow {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 粉丝ID（关注者） */
    private Long followerId;

    /** 被关注者ID */
    private Long followingId;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
