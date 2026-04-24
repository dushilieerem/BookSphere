package com.booksphere.agent.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * BookMate Agent 事件定义
 * 用于事件驱动的主动式伴读
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AgentEvent {
    
    /**
     * 事件类型
     */
    private EventType eventType;
    
    /**
     * 用户ID
     */
    private Long userId;
    
    /**
     * 书籍ID（可选）
     */
    private Long bookId;
    
    /**
     * 事件发生时间
     */
    private LocalDateTime eventTime;
    
    /**
     * 事件数据
     */
    private Map<String, Object> data;
    
    /**
     * 事件类型枚举
     * 根据设计规范定义的事件类型
     */
    public enum EventType {
        /**
         * 书籍状态变更事件
         * 用户刚读完一本书
         */
        BOOK_STATUS_CHANGE,
        
        /**
         * 夜间阅读事件
         * 用户在夜间阅读
         */
        USER_NIGHT_READING,
        
        /**
         * 用户主动聊天事件
         * 用户在聊天框发送消息
         */
        USER_CHAT_MESSAGE,
        
        /**
         * 用户兴趣变更事件
         */
        USER_INTEREST_CHANGE,
        
        /**
         * 系统定时触发事件
         */
        SYSTEM_SCHEDULED_TRIGGER
    }
}