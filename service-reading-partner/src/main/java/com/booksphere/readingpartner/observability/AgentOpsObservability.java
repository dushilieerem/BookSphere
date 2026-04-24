package com.booksphere.readingpartner.observability;

import com.booksphere.readingpartner.context.UserContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 全链路AI可观测性系统
 * 解决AI黑盒问题，方便开发排查"为什么昨天它胡言乱语了"
 */
@Slf4j
@Component
public class AgentOpsObservability {
    
    // Trace存储
    private final Map<String, AgentTrace> traceStore = new ConcurrentHashMap<>();
    
    // 性能指标
    private final PerformanceMetrics performanceMetrics = new PerformanceMetrics();
    
    // 配置
    private static final int MAX_TRACE_STORE_SIZE = 10000;
    private static final long TRACE_RETENTION_MS = 7 * 24 * 60 * 60 * 1000L; // 7天
    
    /**
     * 开始新的Trace
     */
    public String startTrace(String operation, Map<String, Object> initialContext) {
        String traceId = generateTraceId();
        
        AgentTrace trace = new AgentTrace(traceId);
        trace.setOperation(operation);
        trace.setStartTime(Instant.now());
        trace.setUserId(UserContext.getUserId());
        trace.setBookId(UserContext.getBookId());
        trace.setInitialContext(initialContext);
        
        traceStore.put(traceId, trace);
        
        // 清理过期Trace
        cleanupExpiredTraces();
        
        log.debug("开始Trace - traceId: {}, operation: {}", traceId, operation);
        
        return traceId;
    }
    
    /**
     * 添加Trace事件
     */
    public void addTraceEvent(String traceId, String eventType, String eventName, 
                             Map<String, Object> eventData) {
        AgentTrace trace = traceStore.get(traceId);
        if (trace == null) {
            log.warn("Trace不存在 - traceId: {}", traceId);
            return;
        }
        
        TraceEvent event = new TraceEvent();
        event.setEventType(eventType);
        event.setEventName(eventName);
        event.setTimestamp(Instant.now());
        event.setEventData(eventData);
        
        trace.addEvent(event);
        
        log.debug("添加Trace事件 - traceId: {}, event: {}", traceId, eventName);
    }
    
    /**
     * 记录检索结果
     */
    public void recordRetrieval(String traceId, String retrievalType, 
                               List<Map<String, Object>> results, long durationMs) {
        Map<String, Object> eventData = new HashMap<>();
        eventData.put("retrieval_type", retrievalType);
        eventData.put("result_count", results.size());
        eventData.put("duration_ms", durationMs);
        eventData.put("sample_results", results.size() > 3 ? 
                results.subList(0, 3) : results);
        
        addTraceEvent(traceId, "retrieval", retrievalType + "_retrieval", eventData);
        
        // 更新性能指标
        performanceMetrics.recordRetrieval(retrievalType, durationMs, results.size());
    }
    
    /**
     * 记录LLM调用
     */
    public void recordLLMCall(String traceId, String modelType, String prompt, 
                             String response, long durationMs, int tokenUsage) {
        Map<String, Object> eventData = new HashMap<>();
        eventData.put("model_type", modelType);
        eventData.put("prompt_length", prompt.length());
        eventData.put("response_length", response.length());
        eventData.put("duration_ms", durationMs);
        eventData.put("token_usage", tokenUsage);
        eventData.put("prompt_sample", prompt.substring(0, Math.min(200, prompt.length())));
        eventData.put("response_sample", response.substring(0, Math.min(200, response.length())));
        
        addTraceEvent(traceId, "llm", modelType + "_call", eventData);
        
        // 更新性能指标
        performanceMetrics.recordLLMCall(modelType, durationMs, tokenUsage);
    }
    
    /**
     * 记录工具调用
     */
    public void recordToolCall(String traceId, String toolName, 
                              Map<String, Object> parameters, Object result, 
                              long durationMs, boolean success) {
        Map<String, Object> eventData = new HashMap<>();
        eventData.put("tool_name", toolName);
        eventData.put("parameters", parameters);
        eventData.put("result_type", result != null ? result.getClass().getSimpleName() : "null");
        eventData.put("duration_ms", durationMs);
        eventData.put("success", success);
        
        addTraceEvent(traceId, "tool", toolName + "_call", eventData);
        
        // 更新性能指标
        performanceMetrics.recordToolCall(toolName, durationMs, success);
    }
    
    /**
     * 记录路由决策
     */
    public void recordRoutingDecision(String traceId, String intent, 
                                     double confidence, String method) {
        Map<String, Object> eventData = new HashMap<>();
        eventData.put("intent", intent);
        eventData.put("confidence", confidence);
        eventData.put("routing_method", method);
        
        addTraceEvent(traceId, "routing", "intent_routing", eventData);
    }
    
    /**
     * 记录防剧透检查
     */
    public void recordSpoilerCheck(String traceId, int userPage, 
                                  boolean spoilerDetected, Integer spoilerPage) {
        Map<String, Object> eventData = new HashMap<>();
        eventData.put("user_current_page", userPage);
        eventData.put("spoiler_detected", spoilerDetected);
        eventData.put("spoiler_page", spoilerPage);
        
        addTraceEvent(traceId, "security", "spoiler_check", eventData);
        
        // 更新安全指标
        if (spoilerDetected) {
            performanceMetrics.recordSpoilerBlocked();
        }
    }
    
    /**
     * 记录多智能体审查
     */
    public void recordCritique(String traceId, String criticType, 
                              boolean passed, double score, String issues) {
        Map<String, Object> eventData = new HashMap<>();
        eventData.put("critic_type", criticType);
        eventData.put("passed", passed);
        eventData.put("score", score);
        eventData.put("issues", issues);
        
        addTraceEvent(traceId, "critique", criticType + "_critique", eventData);
        
        // 更新审查指标
        performanceMetrics.recordCritique(criticType, passed, score);
    }
    
    /**
     * 完成Trace
     */
    public void completeTrace(String traceId, boolean success, String finalResponse, 
                             Map<String, Object> finalMetrics) {
        AgentTrace trace = traceStore.get(traceId);
        if (trace == null) {
            log.warn("Trace不存在 - traceId: {}", traceId);
            return;
        }
        
        trace.setEndTime(Instant.now());
        trace.setSuccess(success);
        trace.setFinalResponse(finalResponse);
        trace.setFinalMetrics(finalMetrics);
        trace.setCompleted(true);
        
        // 计算总耗时
        long totalDuration = trace.getEndTime().toEpochMilli() - trace.getStartTime().toEpochMilli();
        trace.setTotalDurationMs(totalDuration);
        
        // 更新总体性能指标
        performanceMetrics.recordCompleteOperation(totalDuration, success);
        
        log.info("完成Trace - traceId: {}, duration: {}ms, success: {}", 
                traceId, totalDuration, success);
        
        // 持久化Trace（这里只是记录日志，实际应该存储到ES）
        persistTrace(trace);
    }
    
    /**
     * 获取Trace详情
     */
    public AgentTrace getTrace(String traceId) {
        return traceStore.get(traceId);
    }
    
    /**
     * 搜索Trace
     */
    public List<AgentTrace> searchTraces(String userId, String bookId, 
                                        String operation, Instant from, Instant to) {
        return traceStore.values().stream()
                .filter(trace -> {
                    if (userId != null && !userId.equals(trace.getUserId())) {
                        return false;
                    }
                    if (bookId != null && !bookId.equals(trace.getBookId())) {
                        return false;
                    }
                    if (operation != null && !operation.equals(trace.getOperation())) {
                        return false;
                    }
                    if (from != null && trace.getStartTime().isBefore(from)) {
                        return false;
                    }
                    if (to != null && trace.getStartTime().isAfter(to)) {
                        return false;
                    }
                    return true;
                })
                .sorted(Comparator.comparing(AgentTrace::getStartTime).reversed())
                .limit(100)
                .toList();
    }
    
    /**
     * 获取性能指标
     */
    public PerformanceMetrics getPerformanceMetrics() {
        return performanceMetrics.copy();
    }
    
    /**
     * 生成Trace ID
     */
    private String generateTraceId() {
        return "trace_" + Instant.now().toEpochMilli() + "_" + 
                UUID.randomUUID().toString().substring(0, 8);
    }
    
    /**
     * 清理过期Trace
     */
    private void cleanupExpiredTraces() {
        if (traceStore.size() > MAX_TRACE_STORE_SIZE) {
            Instant cutoff = Instant.now().minusMillis(TRACE_RETENTION_MS);
            
            traceStore.entrySet().removeIf(entry -> 
                    entry.getValue().getStartTime().isBefore(cutoff));
            
            log.info("清理过期Trace，当前数量: {}", traceStore.size());
        }
    }
    
    /**
     * 持久化Trace（模拟）
     */
    private void persistTrace(AgentTrace trace) {
        // 实际应该存储到Elasticsearch或其他持久化存储
        // 这里只是记录日志
        log.debug("持久化Trace - traceId: {}, events: {}", 
                trace.getTraceId(), trace.getEvents().size());
    }
    
    /**
     * Trace类
     */
    @lombok.Data
    public static class AgentTrace {
        private final String traceId;
        private String operation;
        private Long userId;
        private Long bookId;
        private Instant startTime;
        private Instant endTime;
        private long totalDurationMs;
        private boolean success;
        private boolean completed;
        private String finalResponse;
        private Map<String, Object> initialContext;
        private Map<String, Object> finalMetrics;
        private final List<TraceEvent> events = new ArrayList<>();
        
        public void addEvent(TraceEvent event) {
            events.add(event);
        }
    }
    
    /**
     * Trace事件类
     */
    @lombok.Data
    public static class TraceEvent {
        private String eventType;
        private String eventName;
        private Instant timestamp;
        private Map<String, Object> eventData;
    }
    
    /**
     * 性能指标类
     */
    @lombok.Data
    public static class PerformanceMetrics {
        // 总体指标
        private final AtomicLong totalOperations = new AtomicLong(0);
        private final AtomicLong successfulOperations = new AtomicLong(0);
        private final AtomicLong failedOperations = new AtomicLong(0);
        private final AtomicLong totalDurationMs = new AtomicLong(0);
        
        // 检索指标
        private final Map<String, RetrievalMetrics> retrievalMetrics = new ConcurrentHashMap<>();
        
        // LLM指标
        private final Map<String, LLMMetrics> llmMetrics = new ConcurrentHashMap<>();
        
        // 工具指标
        private final Map<String, ToolMetrics> toolMetrics = new ConcurrentHashMap<>();
        
        // 安全指标
        private final AtomicLong spoilerBlocks = new AtomicLong(0);
        
        // 审查指标
        private final Map<String, CritiqueMetrics> critiqueMetrics = new ConcurrentHashMap<>();
        
        public void recordCompleteOperation(long durationMs, boolean success) {
            totalOperations.incrementAndGet();
            totalDurationMs.addAndGet(durationMs);
            
            if (success) {
                successfulOperations.incrementAndGet();
            } else {
                failedOperations.incrementAndGet();
            }
        }
        
        public void recordRetrieval(String type, long durationMs, int resultCount) {
            RetrievalMetrics metrics = retrievalMetrics.computeIfAbsent(
                    type, k -> new RetrievalMetrics());
            metrics.recordCall(durationMs, resultCount);
        }
        
        public void recordLLMCall(String modelType, long durationMs, int tokenUsage) {
            LLMMetrics metrics = llmMetrics.computeIfAbsent(
                    modelType, k -> new LLMMetrics());
            metrics.recordCall(durationMs, tokenUsage);
        }
        
        public void recordToolCall(String toolName, long durationMs, boolean success) {
            ToolMetrics metrics = toolMetrics.computeIfAbsent(
                    toolName, k -> new ToolMetrics());
            metrics.recordCall(durationMs, success);
        }
        
        public void recordSpoilerBlocked() {
            spoilerBlocks.incrementAndGet();
        }
        
        public void recordCritique(String criticType, boolean passed, double score) {
            CritiqueMetrics metrics = critiqueMetrics.computeIfAbsent(
                    criticType, k -> new CritiqueMetrics());
            metrics.recordCritique(passed, score);
        }
        
        public double getSuccessRate() {
            long total = totalOperations.get();
            if (total == 0) {
                return 1.0;
            }
            return (double) successfulOperations.get() / total;
        }
        
        public double getAverageDurationMs() {
            long total = totalOperations.get();
            if (total == 0) {
                return 0.0;
            }
            return (double) totalDurationMs.get() / total;
        }
        
        public PerformanceMetrics copy() {
            PerformanceMetrics copy = new PerformanceMetrics();
            
            copy.totalOperations.set(this.totalOperations.get());
            copy.successfulOperations.set(this.successfulOperations.get());
            copy.failedOperations.set(this.failedOperations.get());
            copy.totalDurationMs.set(this.totalDurationMs.get());
            copy.spoilerBlocks.set(this.spoilerBlocks.get());
            
            // 深度复制Map
            this.retrievalMetrics.forEach((k, v) -> 
                    copy.retrievalMetrics.put(k, v.copy()));
            this.llmMetrics.forEach((k, v) -> 
                    copy.llmMetrics.put(k, v.copy()));
            this.toolMetrics.forEach((k, v) -> 
                    copy.toolMetrics.put(k, v.copy()));
            this.critiqueMetrics.forEach((k, v) -> 
                    copy.critiqueMetrics.put(k, v.copy()));
            
            return copy;
        }
        
        @Override
        public String toString() {
            return String.format(
                    "PerformanceMetrics{total=%d, successRate=%.2f, avgDuration=%.1fms, spoilerBlocks=%d}",
                    totalOperations.get(), getSuccessRate(), getAverageDurationMs(), spoilerBlocks.get()
            );
        }
    }
    
    /**
     * 检索指标
     */
    @lombok.Data
    public static class RetrievalMetrics {
        private final AtomicLong callCount = new AtomicLong(0);
        private final AtomicLong totalDurationMs = new AtomicLong(0);
        private final AtomicLong totalResults = new AtomicLong(0);
        
        public void recordCall(long durationMs, int resultCount) {
            callCount.incrementAndGet();
            totalDurationMs.addAndGet(durationMs);
            totalResults.addAndGet(resultCount);
        }
        
        public double getAverageDurationMs() {
            long count = callCount.get();
            if (count == 0) {
                return 0.0;
            }
            return (double) totalDurationMs.get() / count;
        }
        
        public double getAverageResults() {
            long count = callCount.get();
            if (count == 0) {
                return 0.0;
            }
            return (double) totalResults.get() / count;
        }
        
        public RetrievalMetrics copy() {
            RetrievalMetrics copy = new RetrievalMetrics();
            copy.callCount.set(this.callCount.get());
            copy.totalDurationMs.set(this.totalDurationMs.get());
            copy.totalResults.set(this.totalResults.get());
            return copy;
        }
    }
    
    /**
     * LLM指标
     */
    @lombok.Data
    public static class LLMMetrics {
        private final AtomicLong callCount = new AtomicLong(0);
        private final AtomicLong totalDurationMs = new AtomicLong(0);
        private final AtomicLong totalTokens = new AtomicLong(0);
        
        public void recordCall(long durationMs, int tokenUsage) {
            callCount.incrementAndGet();
            totalDurationMs.addAndGet(durationMs);
            totalTokens.addAndGet(tokenUsage);
        }
        
        public double getAverageDurationMs() {
            long count = callCount.get();
            if (count == 0) {
                return 0.0;
            }
            return (double) totalDurationMs.get() / count;
        }
        
        public double getAverageTokens() {
            long count = callCount.get();
            if (count == 0) {
                return 0.0;
            }
            return (double) totalTokens.get() / count;
        }
        
        public LLMMetrics copy() {
            LLMMetrics copy = new LLMMetrics();
            copy.callCount.set(this.callCount.get());
            copy.totalDurationMs.set(this.totalDurationMs.get());
            copy.totalTokens.set(this.totalTokens.get());
            return copy;
        }
    }
    
    /**
     * 工具指标
     */
    @lombok.Data
    public static class ToolMetrics {
        private final AtomicLong callCount = new AtomicLong(0);
        private final AtomicLong successCount = new AtomicLong(0);
        private final AtomicLong totalDurationMs = new AtomicLong(0);
        
        public void recordCall(long durationMs, boolean success) {
            callCount.incrementAndGet();
            totalDurationMs.addAndGet(durationMs);
            if (success) {
                successCount.incrementAndGet();
            }
        }
        
        public double getSuccessRate() {
            long count = callCount.get();
            if (count == 0) {
                return 1.0;
            }
            return (double) successCount.get() / count;
        }
        
        public double getAverageDurationMs() {
            long count = callCount.get();
            if (count == 0) {
                return 0.0;
            }
            return (double) totalDurationMs.get() / count;
        }
        
        public ToolMetrics copy() {
            ToolMetrics copy = new ToolMetrics();
            copy.callCount.set(this.callCount.get());
            copy.successCount.set(this.successCount.get());
            copy.totalDurationMs.set(this.totalDurationMs.get());
            return copy;
        }
    }
    
    /**
     * 审查指标
     */
    @lombok.Data
    public static class CritiqueMetrics {
        private final AtomicLong critiqueCount = new AtomicLong(0);
        private final AtomicLong passedCount = new AtomicLong(0);
        private final AtomicLong totalScore = new AtomicLong(0);
        
        public void recordCritique(boolean passed, double score) {
            critiqueCount.incrementAndGet();
            if (passed) {
                passedCount.incrementAndGet();
            }
            totalScore.addAndGet((long) (score * 100));
        }
        
        public double getPassRate() {
            long count = critiqueCount.get();
            if (count == 0) {
                return 1.0;
            }
            return (double) passedCount.get() / count;
        }
        
        public double getAverageScore() {
            long count = critiqueCount.get();
            if (count == 0) {
                return 1.0;
            }
            return (double) totalScore.get() / count / 100.0;
        }
        
        public CritiqueMetrics copy() {
            CritiqueMetrics copy = new CritiqueMetrics();
            copy.critiqueCount.set(this.critiqueCount.get());
            copy.passedCount.set(this.passedCount.get());
            copy.totalScore.set(this.totalScore.get());
            return copy;
        }
    }
}