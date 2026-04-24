package com.booksphere.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * WebSocket配置
 * 用于实时推送解析进度
 */
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {
    
    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        // 注册WebSocket处理器
        registry.addHandler(new BookProgressWebSocketHandler(), "/ws/book-progress")
                .setAllowedOrigins("*") // 允许所有来源（生产环境应限制）
                .withSockJS(); // 支持SockJS降级
        
        log.info("✅ WebSocket配置完成 - 端点: /ws/book-progress");
    }
    
    // 添加日志
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(WebSocketConfig.class);
}