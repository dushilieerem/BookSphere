package com.booksphere.readingpartner.client;

import com.alibaba.csp.sentinel.Entry;
import com.alibaba.csp.sentinel.SphU;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.alibaba.csp.sentinel.slots.block.degrade.DegradeRule;
import com.alibaba.csp.sentinel.slots.block.degrade.DegradeRuleManager;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRule;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRuleManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 熔断降级与多模型轮询客户端
 * 保障在第三方大模型API宕机时，业务依然可用
 */
@Slf4j
@Component
public class GracefulLLMClient {
    
    private final ChatClient primaryClient;      // 主模型（如Qwen-Max）
    private final ChatClient secondaryClient;    // 备用模型（如Qwen-Turbo）
    private final ChatClient fallbackClient;     // 兜底模型（如本地部署模型）
    
    // 模型健康状态
    private final Map<String, ModelHealth> modelHealth = new ConcurrentHashMap<>();
    
    // 轮询计数器
    private final AtomicInteger roundRobinCounter = new AtomicInteger(0);
    
    // 配置参数
    private static final int MAX_RETRIES = 3;
    private static final long RETRY_DELAY_MS = 1000;
    private static final int CIRCUIT_BREAKER_THRESHOLD = 5;
    private static final long CIRCUIT_BREAKER_RESET_MS = 60000;
    
    public GracefulLLMClient(
            @Qualifier("primaryChatClient") ChatClient primaryClient,
            @Qualifier("secondaryChatClient") ChatClient secondaryClient,
            @Qualifier("fallbackChatClient") ChatClient fallbackClient) {
        this.primaryClient = primaryClient;
        this.secondaryClient = secondaryClient;
        this.fallbackClient = fallbackClient;
        
        // 初始化模型健康状态
        modelHealth.put("primary", new ModelHealth("primary"));
        modelHealth.put("secondary", new ModelHealth("secondary"));
        modelHealth.put("fallback", new ModelHealth("fallback"));
    }
    
    @PostConstruct
    public void init() {
        initSentinelRules();
        startHealthCheck();
        log.info("GracefulLLMClient初始化完成");
    }
    
    /**
     * 智能调用LLM（带熔断降级）
     */
    public ChatResponse callWithGracefulDegradation(Prompt prompt, Map<String, Object> options) {
        String resourceName = "llm_api_call";
        
        try (Entry entry = SphU.entry(resourceName)) {
            // 尝试主模型
            return callWithRetry("primary", prompt, options, 0);
            
        } catch (BlockException e) {
            log.warn("LLM调用被限流/熔断，尝试备用模型");
            
            // 主模型熔断，尝试备用模型
            try {
                return callWithRetry("secondary", prompt, options, 0);
            } catch (Exception ex) {
                log.error("备用模型也失败，使用兜底方案", ex);
                return callFallback(prompt, options);
            }
        } catch (Exception e) {
            log.error("LLM调用异常，尝试备用模型", e);
            
            // 记录主模型失败
            modelHealth.get("primary").recordFailure();
            
            // 尝试备用模型
            try {
                return callWithRetry("secondary", prompt, options, 0);
            } catch (Exception ex) {
                log.error("备用模型也失败，使用兜底方案", ex);
                return callFallback(prompt, options);
            }
        }
    }
    
    /**
     * 带重试的模型调用
     */
    private ChatResponse callWithRetry(String modelType, Prompt prompt, 
                                      Map<String, Object> options, int retryCount) {
        if (retryCount >= MAX_RETRIES) {
            throw new RuntimeException("达到最大重试次数");
        }
        
        // 检查模型健康状态
        ModelHealth health = modelHealth.get(modelType);
        if (health.isCircuitBreakerOpen()) {
            log.warn("模型 {} 熔断器已打开，跳过", modelType);
            throw new RuntimeException("模型熔断器已打开");
        }
        
        try {
            ChatClient client = getClientByType(modelType);
            ChatResponse response = client.prompt(prompt)
                    .call()
                    .chatResponse();
            
            // 记录成功
            health.recordSuccess();
            return response;
            
        } catch (Exception e) {
            log.error("模型 {} 调用失败，重试 {}/{}", modelType, retryCount + 1, MAX_RETRIES, e);
            
            // 记录失败
            health.recordFailure();
            
            // 等待后重试
            try {
                Thread.sleep(RETRY_DELAY_MS);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
            }
            
            return callWithRetry(modelType, prompt, options, retryCount + 1);
        }
    }
    
    /**
     * 兜底调用
     */
    private ChatResponse callFallback(Prompt prompt, Map<String, Object> options) {
        log.info("使用兜底方案");
        
        try {
            // 尝试兜底模型
            return fallbackClient.prompt(prompt)
                    .call()
                    .chatResponse();
            
        } catch (Exception e) {
            log.error("兜底模型也失败，返回极简响应", e);
            
            // 极致兜底：返回简单提示
            return createMinimalResponse();
        }
    }
    
    /**
     * 流式调用（带熔断降级）
     */
    public Object callStreamWithGracefulDegradation(Prompt prompt, Map<String, Object> options) {
        // 简化实现，实际应该支持流式响应
        return callWithGracefulDegradation(prompt, options);
    }
    
    /**
     * 获取健康状态最好的模型
     */
    public String getHealthiestModel() {
        return modelHealth.entrySet().stream()
                .filter(entry -> !entry.getValue().isCircuitBreakerOpen())
                .max(Map.Entry.comparingByValue((h1, h2) -> 
                        Double.compare(h1.getSuccessRate(), h2.getSuccessRate())))
                .map(Map.Entry::getKey)
                .orElse("fallback");
    }
    
    /**
     * 轮询选择模型
     */
    public String getNextModelByRoundRobin() {
        List<String> availableModels = modelHealth.entrySet().stream()
                .filter(entry -> !entry.getValue().isCircuitBreakerOpen())
                .map(Map.Entry::getKey)
                .toList();
        
        if (availableModels.isEmpty()) {
            return "fallback";
        }
        
        int index = roundRobinCounter.getAndIncrement() % availableModels.size();
        return availableModels.get(index);
    }
    
    /**
     * 获取指定类型的客户端
     */
    private ChatClient getClientByType(String modelType) {
        return switch (modelType) {
            case "primary" -> primaryClient;
            case "secondary" -> secondaryClient;
            case "fallback" -> fallbackClient;
            default -> throw new IllegalArgumentException("未知的模型类型: " + modelType);
        };
    }
    
    /**
     * 创建极简响应
     */
/**
     * 创建极简响应
     */
    private ChatResponse createMinimalResponse() {
        // 返回极简响应，避免完全不可用
        // 修改点：许多 Spring AI 版本支持直接传入字符串自动封装 AssistantMessage
        Generation generation = new Generation("AI导师正在休息，建议您直接阅读原文相关内容。");
        
        return new ChatResponse(List.of(generation));
    }
    
    /**
     * 初始化Sentinel规则
     */
    private void initSentinelRules() {
        // 流控规则：QPS限制
        List<FlowRule> flowRules = new ArrayList<>();
        FlowRule flowRule = new FlowRule();
        flowRule.setResource("llm_api_call");
        flowRule.setGrade(com.alibaba.csp.sentinel.slots.block.RuleConstant.FLOW_GRADE_QPS);
        flowRule.setCount(100); // 100 QPS
        flowRules.add(flowRule);
        FlowRuleManager.loadRules(flowRules);
        
        // 熔断规则：慢调用比例
        List<DegradeRule> degradeRules = new ArrayList<>();
        DegradeRule degradeRule = new DegradeRule();
        degradeRule.setResource("llm_api_call");
        degradeRule.setGrade(com.alibaba.csp.sentinel.slots.block.RuleConstant.DEGRADE_GRADE_RT);
        degradeRule.setCount(2000); // RT阈值2000ms
        degradeRule.setTimeWindow(10); // 熔断时间10秒
        degradeRule.setMinRequestAmount(5); // 最小请求数
        degradeRule.setStatIntervalMs(1000); // 统计窗口1秒
        degradeRules.add(degradeRule);
        DegradeRuleManager.loadRules(degradeRules);
        
        log.info("Sentinel规则初始化完成");
    }
    
    /**
     * 启动健康检查
     */
    private void startHealthCheck() {
        new Thread(() -> {
            while (true) {
                try {
                    Thread.sleep(30000); // 每30秒检查一次
                    
                    // 检查并重置熔断器
                    modelHealth.values().forEach(ModelHealth::checkAndResetCircuitBreaker);
                    
                    // 记录健康状态
                    log.debug("模型健康状态: {}", modelHealth);
                    
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }, "model-health-checker").start();
    }
    
    /**
     * 模型健康状态类
     */
    private static class ModelHealth {
        private final String modelName;
        private final AtomicInteger successCount = new AtomicInteger(0);
        private final AtomicInteger failureCount = new AtomicInteger(0);
        private volatile long circuitBreakerOpenedAt = 0;
        private volatile boolean circuitBreakerOpen = false;
        
        public ModelHealth(String modelName) {
            this.modelName = modelName;
        }
        
        public void recordSuccess() {
            successCount.incrementAndGet();
            // 连续成功可以重置失败计数
            if (successCount.get() >= 3) {
                failureCount.set(0);
            }
        }
        
        public void recordFailure() {
            failureCount.incrementAndGet();
            successCount.set(0);
            
            // 检查是否需要打开熔断器
            if (failureCount.get() >= CIRCUIT_BREAKER_THRESHOLD) {
                circuitBreakerOpen = true;
                circuitBreakerOpenedAt = System.currentTimeMillis();
                log.warn("模型 {} 熔断器打开", modelName);
            }
        }
        
        public void checkAndResetCircuitBreaker() {
            if (circuitBreakerOpen && 
                System.currentTimeMillis() - circuitBreakerOpenedAt > CIRCUIT_BREAKER_RESET_MS) {
                circuitBreakerOpen = false;
                failureCount.set(0);
                successCount.set(0);
                log.info("模型 {} 熔断器重置", modelName);
            }
        }
        
        public boolean isCircuitBreakerOpen() {
            return circuitBreakerOpen;
        }
        
        public double getSuccessRate() {
            int total = successCount.get() + failureCount.get();
            if (total == 0) {
                return 1.0; // 默认认为健康
            }
            return (double) successCount.get() / total;
        }
        
        @Override
        public String toString() {
            return String.format("ModelHealth{name=%s, success=%d, failure=%d, circuitOpen=%s, rate=%.2f}", 
                    modelName, successCount.get(), failureCount.get(), circuitBreakerOpen, getSuccessRate());
        }
    }
}