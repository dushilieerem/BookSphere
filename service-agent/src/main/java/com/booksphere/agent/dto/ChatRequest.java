package com.booksphere.agent.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 聊天请求DTO
 */
@Data
public class ChatRequest {
    
    /**
     * 用户ID（由网关透传）
     */
    private Long userId;
    
    /**
     * 聊天消息内容
     */
    @NotBlank(message = "消息内容不能为空")
    private String message;
    
    /**
     * 书籍ID（可选，用于上下文）
     */
    private Long bookId;
    
    /**
     * 会话ID（可选，用于多轮对话）
     */
    private String sessionId;
}