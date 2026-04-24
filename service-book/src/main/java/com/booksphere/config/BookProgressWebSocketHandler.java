package com.booksphere.config;

import com.booksphere.dto.ProgressMessage;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 书籍解析进度WebSocket处理器
 * 管理用户连接和进度推送
 */
@Slf4j
public class BookProgressWebSocketHandler extends TextWebSocketHandler {
    
    /**
     * 存储用户会话
     * key: userId, value: WebSocketSession
     */
    private static final Map<Long, WebSocketSession> userSessions = new ConcurrentHashMap<>();
    
    /**
     * 存储书籍与用户的映射关系
     * key: bookId, value: userId
     */
    private static final Map<Long, Long> bookUserMap = new ConcurrentHashMap<>();
    
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    /**
     * 连接建立时调用
     */
    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        // 从session中获取userId（前端连接时需要传递userId参数）
        Map<String, Object> attributes = session.getAttributes();
        Long userId = (Long) attributes.get("userId");
        
        if (userId != null) {
            userSessions.put(userId, session);
            log.info("🔗 WebSocket连接建立 - userId: {}, sessionId: {}", userId, session.getId());
        } else {
            log.warn("⚠️ WebSocket连接未提供userId - sessionId: {}", session.getId());
            session.close(CloseStatus.NOT_ACCEPTABLE.withReason("未提供用户ID"));
        }
    }
    
    /**
     * 处理收到的消息
     */
    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        String payload = message.getPayload();
        log.debug("📨 收到WebSocket消息: {}", payload);
        
        try {
            // 解析消息
            Map<String, Object> data = objectMapper.readValue(payload, Map.class);
            String type = (String) data.get("type");
            Long userId = (Long) session.getAttributes().get("userId");
            
            if ("SUBSCRIBE".equals(type)) {
                // 订阅书籍进度
                Long bookId = ((Number) data.get("bookId")).longValue();
                bookUserMap.put(bookId, userId);
                log.info("📋 用户订阅书籍进度 - userId: {}, bookId: {}", userId, bookId);
                
                // 发送确认消息
                sendMessageToUser(userId, ProgressMessage.progress(bookId, 0, "已订阅进度推送"));
            }
            
        } catch (Exception e) {
            log.error("❌ 处理WebSocket消息失败: {}", e.getMessage());
        }
    }
    
    /**
     * 连接关闭时调用
     */
    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        Long userId = (Long) session.getAttributes().get("userId");
        if (userId != null) {
            userSessions.remove(userId);
            
            // 清理书籍订阅
            bookUserMap.entrySet().removeIf(entry -> entry.getValue().equals(userId));
            
            log.info("🔌 WebSocket连接关闭 - userId: {}, status: {}", userId, status);
        }
    }
    
    /**
     * 向指定用户发送消息
     */
    public void sendMessageToUser(Long userId, ProgressMessage message) {
        WebSocketSession session = userSessions.get(userId);
        if (session != null && session.isOpen()) {
            try {
                String jsonMessage = objectMapper.writeValueAsString(message);
                session.sendMessage(new TextMessage(jsonMessage));
                log.debug("📤 向用户发送进度消息 - userId: {}, bookId: {}, progress: {}%", 
                        userId, message.getBookId(), message.getProgress());
            } catch (IOException e) {
                log.error("❌ 发送WebSocket消息失败 - userId: {}, error: {}", userId, e.getMessage());
                // 移除失效的session
                userSessions.remove(userId);
            }
        }
    }
    
    /**
     * 向订阅了指定书籍的所有用户发送消息
     */
    public void sendMessageToBookSubscribers(Long bookId, ProgressMessage message) {
        Long userId = bookUserMap.get(bookId);
        if (userId != null) {
            sendMessageToUser(userId, message);
        } else {
            log.debug("📭 书籍 {} 暂无订阅用户", bookId);
        }
    }
    
    /**
     * 广播消息给所有用户
     */
    public void broadcastMessage(ProgressMessage message) {
        for (Long userId : userSessions.keySet()) {
            sendMessageToUser(userId, message);
        }
    }
    
    /**
     * 获取活跃连接数
     */
    public int getActiveConnections() {
        return userSessions.size();
    }
    
    /**
     * 获取活跃订阅数
     */
    public int getActiveSubscriptions() {
        return bookUserMap.size();
    }
}