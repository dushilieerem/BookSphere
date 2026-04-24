package com.booksphere.agent.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 聊天响应DTO
 */
@Data
public class ChatResponse {
    
    /**
     * 响应ID
     */
    private String responseId;
    
    /**
     * 响应内容
     */
    private String content;
    
    /**
     * 响应时间
     */
    private LocalDateTime responseTime;
    
    /**
     * 是否包含工具调用
     */
    private boolean hasToolCalls;
    
    /**
     * 工具调用结果（如果有）
     */
    private Object toolResults;
    
    /**
     * 会话ID
     */
    private String sessionId;
}