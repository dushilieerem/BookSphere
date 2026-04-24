package com.booksphere.content.vo;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class PostVO {
    private Long id;
    private String content;
    private Integer likeCount;
    private Integer commentCount;
    private String aiStyle;
    private LocalDateTime createTime;

    // 冗余显示信息
    private String username; // 发布者昵称
    private String avatar;   // 发布者头像
    private String bookTitle; // 关联书名
    private String bookCover; // 书籍封面
}