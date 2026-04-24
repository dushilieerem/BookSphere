package com.booksphere.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("t_book") // 👈 适配你新写的表名 t_book
public class Book {
    @TableId(type = IdType.AUTO)
    private Long id;

    private String title; // 👈 适配你新写的字段名 title

    private String author;

    private String cover; // 👈 新增封面字段

    @TableField("file_url")
    private String fileUrl;
    private String aiTags;

    private String category; // 👈 新增分类字段

    @TableField("ai_summary")
    private String aiSummary; // 👈 新增 AI 摘要字段

    @TableField("ai_outline")
    private String aiOutline; // 👈 新增 AI 大纲字段

    @TableField("parse_status")
    private Integer parseStatus;
    private String description;

    @TableField(insertStrategy = FieldStrategy.NEVER)
    private LocalDateTime createTime;
}