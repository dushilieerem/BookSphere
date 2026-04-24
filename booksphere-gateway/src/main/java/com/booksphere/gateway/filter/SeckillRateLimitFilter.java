package com.booksphere.gateway.filter;

import com.alibaba.csp.sentinel.Entry;
import com.alibaba.csp.sentinel.SphU;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.alibaba.csp.sentinel.slots.block.RuleConstant;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRule;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRuleManager;
import com.booksphere.result.Result;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import jakarta.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 秒杀限流过滤器
 * 第一道防线：网关层限流
 */
@Slf4j
@Component
public class SeckillRateLimitFilter implements GlobalFilter, Ordered {
    
    @Value("${seckill.gateway-qps-limit:2000}")
    private int gatewayQpsLimit;
    
    @Value("${seckill.user-rate-limit-seconds:1}")
    private int userRateLimitSeconds;
    
    @Autowired
    private RedisTemplate<String, String> redisTemplate;
    
    @Autowired
    private ObjectMapper objectMapper;
    
    private static final String SECKILL_PATH_PREFIX = "/seckill";
    private static final String USER_RATE_LIMIT_KEY = "seckill:rate:user:";
    private static final String SECKILL_FLOW_RULE = "seckill_flow_rule";
    
    /**
     * 初始化 Sentinel 流控规则
     */
    @PostConstruct
    public void initFlowRules() {
        List<FlowRule> rules = new ArrayList<>();
        
        // 秒杀接口流控规则
        FlowRule rule = new FlowRule();
        rule.setResource(SECKILL_FLOW_RULE);
        rule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        rule.setCount(gatewayQpsLimit); // 单机 QPS 限制
        rule.setLimitApp("default");
        rules.add(rule);
        
        FlowRuleManager.loadRules(rules);
        log.info("✅ 秒杀网关限流规则初始化完成 - QPS限制: {}", gatewayQpsLimit);
    }
    
    @Override
    public int getOrder() {
        // 在鉴权过滤器之后执行
        return -90;
    }
    
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        
        // 只处理秒杀相关接口
        if (!path.startsWith(SECKILL_PATH_PREFIX)) {
            return chain.filter(exchange);
        }
        
        log.info("🛡️ 秒杀请求进入网关限流 - path: {}", path);
        
        // 从请求头中获取用户ID
        String userId = request.getHeaders().getFirst("X-User-Id");
        
        try {
            // ========== 1. Sentinel QPS 限流 ==========
            Entry entry = SphU.entry(SECKILL_FLOW_RULE);
            try {
                // ========== 2. 单用户防刷限流 ==========
                if (userId != null && !checkUserRateLimit(userId)) {
                    log.warn("⛔ 用户请求频率过高 - userId: {}, path: {}", userId, path);
                    return rateLimitResponse(exchange, "请求过于频繁，请稍后再试");
                }
                
                // ========== 3. 记录访问日志（用于风控分析） ==========
                recordAccessLog(userId, request);
                
                // 限流检查通过，继续执行
                return chain.filter(exchange);
                
            } finally {
                entry.exit();
            }
            
        } catch (BlockException e) {
            // Sentinel 限流触发
            log.warn("⛔ 网关QPS限流触发 - path: {}, limit: {}", path, gatewayQpsLimit);
            return rateLimitResponse(exchange, "活动太火爆，请稍后再试");
        } catch (Exception e) {
            log.error("❌ 秒杀限流过滤器异常: {}", e.getMessage(), e);
            return chain.filter(exchange);
        }
    }
    
    /**
     * 检查用户请求频率
     */
    private boolean checkUserRateLimit(String userId) {
        String key = USER_RATE_LIMIT_KEY + userId;
        
        try {
            // 使用 Redis 实现滑动窗口限流
            Long currentTime = System.currentTimeMillis();
            Long windowStart = currentTime - (userRateLimitSeconds * 1000L);
            
            // 移除窗口外的请求
            redisTemplate.opsForZSet().removeRangeByScore(key, 0, windowStart);
            
            // 获取窗口内的请求数
            Long requestCount = redisTemplate.opsForZSet().count(key, windowStart, currentTime);
            
            if (requestCount != null && requestCount >= 1) {
                // 1秒内已经有请求，拒绝
                return false;
            }
            
            // 添加当前请求
            redisTemplate.opsForZSet().add(key, String.valueOf(currentTime), currentTime);
            redisTemplate.expire(key, userRateLimitSeconds + 1, TimeUnit.SECONDS);
            
            return true;
            
        } catch (Exception e) {
            log.error("❌ 用户限流检查失败: {}", e.getMessage());
            // Redis 异常时放行，避免影响正常用户
            return true;
        }
    }
    
    /**
     * 记录访问日志
     */
    private void recordAccessLog(String userId, ServerHttpRequest request) {
        try {
            String ip = getClientIp(request);
            String userAgent = request.getHeaders().getFirst(HttpHeaders.USER_AGENT);
            
            // 这里可以记录到数据库或Redis，用于后续风控分析
            // 简化处理：只记录日志
            log.debug("📝 秒杀访问记录 - userId: {}, ip: {}, ua: {}", userId, ip, userAgent);
            
        } catch (Exception e) {
            log.error("❌ 记录访问日志失败: {}", e.getMessage());
        }
    }
    
    /**
     * 获取客户端IP
     */
    private String getClientIp(ServerHttpRequest request) {
        String ip = request.getHeaders().getFirst("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeaders().getFirst("Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeaders().getFirst("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddress() != null ? 
                 request.getRemoteAddress().getAddress().getHostAddress() : "";
        }
        
        // 多个代理时，第一个IP为真实IP
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        
        return ip;
    }
    
    /**
     * 返回限流响应
     */
    private Mono<Void> rateLimitResponse(ServerWebExchange exchange, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        
        Result<String> result = Result.error(message);
        result.setCode(429); // 429 Too Many Requests
        
        byte[] bytes;
        try {
            bytes = objectMapper.writeValueAsString(result).getBytes(StandardCharsets.UTF_8);
        } catch (JsonProcessingException e) {
            bytes = ("{\"code\":429,\"msg\":\"" + message + "\",\"data\":null}").getBytes(StandardCharsets.UTF_8);
        }
        
        DataBuffer buffer = response.bufferFactory().wrap(bytes);
        return response.writeWith(Mono.just(buffer));
    }
}