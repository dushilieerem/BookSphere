package com.booksphere.agent.tool;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * WebSocket消息推送工具
 * 执行层：原子工具之一
 * 用于向用户发送实时消息
 */
@Slf4j
@Component
public class WebSocketPushTool {
    
    /**
     * 向用户推送消息
     * 
     * @param userId 用户ID
     * @param message 消息内容
     * @param messageType 消息类型
     * @return 是否推送成功
     */
    public boolean pushMessage(Long userId, String message, MessageType messageType) {
        log.info("推送WebSocket消息 - userId: {}, type: {}, message: {}", 
                userId, messageType, message);
        
        try {
            // 1. 安全检查：对消息内容进行XSS过滤
            // 根据设计规范：必须进行HTML转义隔离，防止恶意脚本
            String safeMessage = escapeHtml(message);
            
            // 2. 构建消息体
            WebSocketMessage wsMessage = new WebSocketMessage();
            wsMessage.setType(messageType);
            wsMessage.setContent(safeMessage);
            wsMessage.setTimestamp(System.currentTimeMillis());
            wsMessage.setSender("bookmate");
            
            // 3. 实际推送逻辑
            // TODO: 集成实际的WebSocket服务
            // boolean success = webSocketService.sendToUser(userId, wsMessage);
            boolean success = simulateWebSocketPush(userId, wsMessage);
            
            if (success) {
                log.info("WebSocket消息推送成功 - userId: {}", userId);
            } else {
                log.warn("WebSocket消息推送失败 - userId: {}", userId);
            }
            
            return success;
            
        } catch (Exception e) {
            log.error("WebSocket消息推送异常 - userId: {}", userId, e);
            return false;
        }
    }
    
    /**
     * 推送破冰搭讪消息
     */
    public boolean pushIceBreakerMessage(Long userId, String message) {
        return pushMessage(userId, message, MessageType.ICE_BREAKER);
    }
    
    /**
     * 推送深度讨论回复
     */
    public boolean pushDiscussionReply(Long userId, String message) {
        return pushMessage(userId, message, MessageType.DISCUSSION_REPLY);
    }
    
    /**
     * 推送系统通知
     */
    public boolean pushSystemNotification(Long userId, String message) {
        return pushMessage(userId, message, MessageType.SYSTEM_NOTIFICATION);
    }
    
    /**
     * HTML转义，防止XSS攻击
     * 根据设计规范：必须进行环境隔离
     */
    private String escapeHtml(String input) {
        if (input == null) {
            return "";
        }
        
        return input.replace("&", "&amp;")
                   .replace("<", "&lt;")
                   .replace(">", "&gt;")
                   .replace("\"", "&quot;")
                   .replace("'", "&#x27;")
                   .replace("/", "&#x2F;");
    }
    
    /**
     * 模拟WebSocket推送
     */
    private boolean simulateWebSocketPush(Long userId, WebSocketMessage message) {
        // 模拟推送逻辑
        // 在实际项目中，这里应该调用WebSocket服务
        log.debug("模拟WebSocket推送 - userId: {}, message: {}", userId, message);
        return true;
    }
    
    /**
     * WebSocket消息类型枚举
     */
    public enum MessageType {
        /** 破冰搭讪 */
        ICE_BREAKER,
        /** 深度讨论回复 */
        DISCUSSION_REPLY,
        /** 系统通知 */
        SYSTEM_NOTIFICATION,
        /** 阅读提醒 */
        READING_REMINDER,
        /** 活动通知 */
        ACTIVITY_NOTIFICATION
    }
    
    /**
     * WebSocket消息体
     */
    private static class WebSocketMessage {
        private MessageType type;
        private String content;
        private long timestamp;
        private String sender;
        
        // getters and setters
        public MessageType getType() { return type; }
        public void setType(MessageType type) { this.type = type; }
        
        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }
        
        public long getTimestamp() { return timestamp; }
        public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
        
        public String getSender() { return sender; }
        public void setSender(String sender) { this.sender = sender; }
        
        @Override
        public String toString() {
            return "WebSocketMessage{" +
                    "type=" + type +
                    ", content='" + content + '\'' +
                    ", timestamp=" + timestamp +
                    ", sender='" + sender + '\'' +
                    '}';
        }
    }
}