package com.booksphere.readingpartner.tool;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;

import java.util.Map;

/**
 * Agent工具接口
 * 所有工具必须实现此接口，遵循OpenAPI 3.0规范
 */
public interface AgentTool {
    
    /**
     * 工具名称
     */
    String getName();
    
    /**
     * 工具描述（用于大模型理解）
     */
    String getDescription();
    
    /**
     * 工具参数Schema（JSON Schema格式）
     */
    JsonNode getParametersSchema();
    
    /**
     * 执行工具
     * 
     * @param parameters 工具参数
     * @param context 执行上下文
     * @return 工具执行结果
     */
    ToolResult execute(Map<String, Object> parameters, ToolContext context);
    
    /**
     * 工具执行结果
     */
    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    class ToolResult {
        private boolean success;
        private Object data;
        private String error;
        private Map<String, Object> metadata;
        
        public static ToolResult success(Object data) {
            ToolResult result = new ToolResult();
            result.setSuccess(true);
            result.setData(data);
            return result;
        }
        
        public static ToolResult success(Object data, Map<String, Object> metadata) {
            ToolResult result = new ToolResult();
            result.setSuccess(true);
            result.setData(data);
            result.setMetadata(metadata);
            return result;
        }
        
        public static ToolResult error(String error) {
            ToolResult result = new ToolResult();
            result.setSuccess(false);
            result.setError(error);
            return result;
        }
        
        public static ToolResult error(String error, Map<String, Object> metadata) {
            ToolResult result = new ToolResult();
            result.setSuccess(false);
            result.setError(error);
            result.setMetadata(metadata);
            return result;
        }
    }
    
    /**
     * 工具执行上下文
     */
    @Data
    class ToolContext {
        private Long userId;
        private Long bookId;
        private Integer currentPage;
        private Map<String, Object> sessionState;
        private Map<String, Object> additionalContext;
        
        public static ToolContext create(Long userId, Long bookId, Integer currentPage) {
            ToolContext context = new ToolContext();
            context.setUserId(userId);
            context.setBookId(bookId);
            context.setCurrentPage(currentPage);
            return context;
        }
        
        public ToolContext withSessionState(Map<String, Object> sessionState) {
            this.sessionState = sessionState;
            return this;
        }
        
        public ToolContext withAdditionalContext(Map<String, Object> additionalContext) {
            this.additionalContext = additionalContext;
            return this;
        }
    }
}