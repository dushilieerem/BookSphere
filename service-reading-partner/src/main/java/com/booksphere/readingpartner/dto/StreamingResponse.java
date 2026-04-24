package com.booksphere.readingpartner.dto;

import lombok.Data;

import java.util.Map;

/**
 * 流式响应DTO
 */
@Data
public class StreamingResponse {
    
    /**
     * 响应ID
     */
    private String responseId;
    
    /**
     * 响应内容
     */
    private String content;
    
    /**
     * 是否为最终块
     */
    private boolean isFinal;
    
    /**
     * Trace ID
     */
    private String traceId;
    
    /**
     * 时间戳
     */
    private String timestamp;
    
    /**
     * 引用信息
     */
    private Map<String, Object> citations;
    
    /**
     * 元数据
     */
    private Map<String, Object> metadata;
    
    /**
     * 是否包含错误
     */
    private boolean error;
    
    /**
     * 是否包含剧透警告
     */
    private boolean spoilerWarning;
    
    /**
     * 工具调用结果
     */
    private Map<String, Object> toolResults;
    
    /**
     * 检索上下文
     */
    private Map<String, Object> retrievalContext;
}