package com.booksphere.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * WebSocket 进度推送消息
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProgressMessage {
    
    /**
     * 消息类型
     * PROGRESS: 进度更新
     * COMPLETE: 解析完成
     * ERROR: 解析失败
     */
    private String type;
    
    /**
     * 书籍ID
     */
    private Long bookId;
    
    /**
     * 进度百分比 (0-100)
     */
    private Integer progress;
    
    /**
     * 进度描述
     */
    private String message;
    
    /**
     * 时间戳
     */
    private Long timestamp;
    
    /**
     * 错误信息（当type=ERROR时）
     */
    private String error;
    
    /**
     * 创建进度消息
     */
    public static ProgressMessage progress(Long bookId, Integer progress, String message) {
        return new ProgressMessage("PROGRESS", bookId, progress, message, System.currentTimeMillis(), null);
    }
    
    /**
     * 创建完成消息
     */
    public static ProgressMessage complete(Long bookId, String message) {
        return new ProgressMessage("COMPLETE", bookId, 100, message, System.currentTimeMillis(), null);
    }
    
    /**
     * 创建错误消息
     */
    public static ProgressMessage error(Long bookId, String errorMessage) {
        return new ProgressMessage("ERROR", bookId, 0, "解析失败", System.currentTimeMillis(), errorMessage);
    }
}