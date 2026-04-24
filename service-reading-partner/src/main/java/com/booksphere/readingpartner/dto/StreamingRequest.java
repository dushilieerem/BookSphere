package com.booksphere.readingpartner.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.Map;

/**
 * 流式请求DTO
 */
@Data
public class StreamingRequest {
    
    /**
     * 用户查询内容
     */
    @NotBlank(message = "查询内容不能为空")
    private String query;
    
    /**
     * 关联的书籍ID
     */
    private Long bookId;
    
    /**
     * 会话ID
     */
    private String sessionId;
    
    /**
     * 额外选项
     */
    private Map<String, Object> options;
    
    /**
     * 是否启用流式响应
     */
    private boolean streaming = true;
    
    /**
     * 是否包含引用信息
     */
    private boolean includeCitations = true;
    
    /**
     * 是否启用防剧透检查
     */
    private boolean spoilerProtection = true;
    
    /**
     * 响应语言
     */
    private String language = "zh-CN";
    
    /**
     * 响应风格
     */
    private String style = "friendly";
    
    /**
     * 最大响应长度（字符）
     */
    private Integer maxLength = 1000;
}