package com.booksphere.search.config;

import com.alibaba.csp.sentinel.adapter.spring.webmvc.callback.BlockExceptionHandler;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.alibaba.csp.sentinel.slots.block.authority.AuthorityException;
import com.alibaba.csp.sentinel.slots.block.degrade.DegradeException;
import com.alibaba.csp.sentinel.slots.block.flow.FlowException;
import com.alibaba.csp.sentinel.slots.block.flow.param.ParamFlowException;
import com.alibaba.csp.sentinel.slots.system.SystemBlockException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

/**
 * Sentinel 限流降级配置
 * 实现自定义的流量控制、熔断降级异常处理
 */
@Slf4j
@Configuration
public class SentinelConfig {
    
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    /**
     * 配置 Sentinel 异常处理器
     */
    @Bean
    public BlockExceptionHandler sentinelBlockExceptionHandler() {
        return (HttpServletRequest request, HttpServletResponse response, BlockException e) -> {
            log.warn("Sentinel 触发规则限制: {}", e.getClass().getSimpleName());
            
            Map<String, Object> result = new HashMap<>();
            result.put("code", 429); // 429 表示请求过多
            result.put("success", false);
            result.put("data", null);
            
            // 根据不同的异常类型返回不同的错误提示
            if (e instanceof FlowException) {
                result.put("msg", "接口访问量过大，请稍后再试");
            } else if (e instanceof DegradeException) {
                result.put("msg", "服务暂时不可用，已进入降级保护");
            } else if (e instanceof ParamFlowException) {
                result.put("msg", "热点参数请求过于频繁");
            } else if (e instanceof SystemBlockException) {
                result.put("msg", "系统负载过高，触发系统保护");
            } else if (e instanceof AuthorityException) {
                result.put("msg", "您没有权限访问此资源");
            } else {
                result.put("msg", "请求被限流");
            }
            
            // 修复点：直接使用 429 避免常量解析失败问题
            response.setStatus(429);
            response.setContentType("application/json;charset=utf-8");
            response.setCharacterEncoding("UTF-8");
            
            response.getWriter().write(objectMapper.writeValueAsString(result));
        };
    }
    
    /**
     * Sentinel 规则初始化 (示例)
     */
    public void initSentinelRules() {
        log.info("初始化 Sentinel 业务规则配置...");
        // 此处可通过代码或 Nacos 配置中心动态加载 FlowRule 或 DegradeRule
    }
}