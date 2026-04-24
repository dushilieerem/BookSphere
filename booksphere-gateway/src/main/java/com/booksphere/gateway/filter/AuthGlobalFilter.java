package com.booksphere.gateway.filter;

import com.booksphere.common.util.JwtUtils;
import com.booksphere.gateway.config.JwtConfig;
import com.booksphere.result.Result;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;

/**
 * 全局鉴权过滤器
 *
 * 核心职责：
 * 1. 白名单路径直接放行（登录、注册等）
 * 2. 校验请求头中的 JWT Token
 * 3. 校验成功后，将 userId 透传给下游微服务（X-User-Id Header）
 * 4. 校验失败返回 401 Unauthorized
 */
@Slf4j
@Component
public class AuthGlobalFilter implements GlobalFilter, Ordered {

    @Autowired
    private JwtConfig jwtConfig;

    @Autowired
    private ObjectMapper objectMapper;

    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    @Override
    public int getOrder() {
        // 优先级最高，最先执行
        return -100;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        // ========== 1. 白名单放行 ==========
        if (isWhiteListed(path)) {
            log.debug("⏭️ 白名单路径放行: {}", path);
            return chain.filter(exchange);
        }

        // ========== 2. 提取 Token ==========
        String token = extractToken(request);
        if (token == null) {
            log.warn("⛔ 请求未携带 Token: {}", path);
            return unauthorizedResponse(exchange, "未登录，请先登录");
        }

        // ========== 3. 校验 Token ==========
        try {
            // 先校验 Token 是否有效（会抛异常如果无效）
            JwtUtils.parseToken(token, jwtConfig.getSecret());
            // 从 Token 中提取 userId
            Long userId = JwtUtils.getUserIdFromToken(token, jwtConfig.getSecret());

            log.info("✅ Token 校验通过 - userId: {}, path: {}", userId, path);

            // ========== 4. 透传 userId 到下游 ==========
            ServerHttpRequest mutatedRequest = request.mutate()
                    .header("X-User-Id", String.valueOf(userId))
                    .build();

            return chain.filter(exchange.mutate().request(mutatedRequest).build());

        } catch (Exception e) {
            log.warn("⛔ Token 校验失败: {} - {}", e.getMessage(), path);
            return unauthorizedResponse(exchange, "Token 无效或已过期，请重新登录");
        }
    }

    /**
     * 判断请求路径是否在白名单中
     */
    private boolean isWhiteListed(String path) {
        return jwtConfig.getWhiteList().stream()
                .anyMatch(pattern -> pathMatcher.match(pattern, path));
    }

    /**
     * 从请求头中提取 Token
     * 格式：Authorization: Bearer <token>
     */
    private String extractToken(ServerHttpRequest request) {
        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        return null;
    }

    /**
     * 返回 401 未授权的 JSON 响应
     */
    private Mono<Void> unauthorizedResponse(ServerWebExchange exchange, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);

        Result<String> result = Result.error(message);
        // 覆盖 code 为 401
        result.setCode(401);

        byte[] bytes;
        try {
            bytes = objectMapper.writeValueAsString(result).getBytes(StandardCharsets.UTF_8);
        } catch (JsonProcessingException e) {
            bytes = ("{\"code\":401,\"msg\":\"" + message + "\",\"data\":null}").getBytes(StandardCharsets.UTF_8);
        }

        DataBuffer buffer = response.bufferFactory().wrap(bytes);
        return response.writeWith(Mono.just(buffer));
    }
}
