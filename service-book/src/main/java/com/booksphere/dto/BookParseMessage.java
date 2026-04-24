package com.booksphere.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 书籍解析消息实体
 * RocketMQ 消息体，用于异步解析任务
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class BookParseMessage implements Serializable {
    
    /**
     * 书籍ID
     */
    private Long bookId;
    
    /**
     * 文件在MinIO中的URL
     */
    private String fileUrl;
    
    /**
     * 用户ID（用于WebSocket进度推送）
     */
    private Long userId;
    
    /**
     * 消息创建时间戳
     */
    private Long timestamp;
    
    /**
     * 消息唯一ID（用于幂等性校验）
     */
    private String messageId;
    
    /**
     * 重试次数
     */
    private Integer retryCount = 0;
    
    public BookParseMessage(Long bookId, String fileUrl, Long userId) {
        this.bookId = bookId;
        this.fileUrl = fileUrl;
        this.userId = userId;
        this.timestamp = System.currentTimeMillis();
        this.messageId = "msg_" + bookId + "_" + timestamp;
    }
}