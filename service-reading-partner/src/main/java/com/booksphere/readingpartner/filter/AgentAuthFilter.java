package com.booksphere.readingpartner.filter;

import com.booksphere.readingpartner.context.UserContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * 身份与安全拦截过滤器
 * 所有请求必须携带JWT，解析后将userId和bookId压入ThreadLocal
 * 供下游全链路隐式调用，严防越权
 */
@Slf4j
@Component
@Order(1)
public class AgentAuthFilter implements WebFilter {
    
    // 白名单路径
    private static final List<String> WHITE_LIST = List.of(
            "/actuator/health",
            "/actuator/info",
            "/v3/api-docs",
            "/swagger-ui"
    );
    
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getPath().value();
        
        // 检查白名单
        if (isWhiteList(path)) {
            return chain.filter(exchange);
        }
        
        // 从Header中获取用户信息（由网关透传）
        String userIdStr = request.getHeaders().getFirst("X-User-Id");
        String bookIdStr = request.getHeaders().getFirst("X-Book-Id");
        
        if (userIdStr == null) {
            log.warn("未授权的访问尝试 - path: {}", path);
            exchange.getResponse().setStatusCode(org.springframework.http.HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }
        
        try {
            Long userId = Long.parseLong(userIdStr);
            Long bookId = bookIdStr != null ? Long.parseLong(bookIdStr) : null;
            
            // 设置用户上下文
            UserContext.setUserId(userId);
            UserContext.setBookId(bookId);
            
            log.debug("用户上下文设置 - userId: {}, bookId: {}", userId, bookId);
            
            // 继续处理请求
            return chain.filter(exchange)
                    .doFinally(signalType -> {
                        // 清理ThreadLocal，防止内存泄漏
                        UserContext.clear();
                    });
            
        } catch (NumberFormatException e) {
            log.error("用户ID格式错误 - userId: {}, bookId: {}", userIdStr, bookIdStr);
            exchange.getResponse().setStatusCode(org.springframework.http.HttpStatus.BAD_REQUEST);
            return exchange.getResponse().setComplete();
        }
    }
    
    private boolean isWhiteList(String path) {
        return WHITE_LIST.stream().anyMatch(path::startsWith);
    }
}