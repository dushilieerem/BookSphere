package com.booksphere.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("t_post")
public class Post {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long bookId;

    private String content;

    // AI模拟的文风(如:鲁迅)
    private String aiStyle;

    // 点赞数
    private Integer likeCount;

    // 评论数
    private Integer commentCount;

    // 是否为AI辅助创作: 0-否, 1-是
    private Integer isAiAssisted;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}