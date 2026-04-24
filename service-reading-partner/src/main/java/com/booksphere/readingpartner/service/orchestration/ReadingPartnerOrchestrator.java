package com.booksphere.readingpartner.service.orchestration;

import com.booksphere.readingpartner.cache.SemanticCacheService;
import com.booksphere.readingpartner.client.GracefulLLMClient;
import com.booksphere.readingpartner.critic.MultiAgentCriticSystem;
import com.booksphere.readingpartner.dto.StreamingResponse;
import com.booksphere.readingpartner.memory.MemoryManagementService;
import com.booksphere.readingpartner.observability.AgentOpsObservability;
import com.booksphere.readingpartner.service.embedding.LightweightEmbeddingService;
import com.booksphere.readingpartner.tool.AgentTool;
import com.booksphere.readingpartner.tool.HybridRetrievalTool;
import com.booksphere.readingpartner.tool.ProgressAwareTool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.FluxSink; // 修复点：添加 FluxSink 导入
import reactor.core.publisher.Mono;

import java.util.*;
import java.util.concurrent.CompletableFuture;

/**
 * 阅读陪练编排器主服务
 * 整合所有组件，实现完整的阅读陪练流程
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReadingPartnerOrchestrator {
    
    private final IntentRouterService intentRouterService;
    private final SessionStateService sessionStateService;
    private final SemanticCacheService semanticCacheService;
    private final LightweightEmbeddingService embeddingService;
    private final HybridRetrievalTool hybridRetrievalTool;
    private final ProgressAwareTool progressAwareTool;
    private final GracefulLLMClient llmClient;
    private final MultiAgentCriticSystem criticSystem;
    private final MemoryManagementService memoryService;
    private final AgentOpsObservability observability;
    
    /**
     * 处理流式查询
     * 修复点：将 StreamingResponse.Chunk 改为 Chunk
     */
    public Flux<Chunk> processStreamingQuery(String query, Long bookId, Map<String, Object> options) {
        return Flux.create(sink -> {
            CompletableFuture.runAsync(() -> {
                try {
                    String traceId = observability.startTrace("streaming_query", Map.of(
                            "query", query,
                            "bookId", bookId,
                            "options", options
                    ));
                    
                    // 1. 检查语义缓存
                    checkSemanticCache(query, bookId, traceId)
                            .thenCompose(cacheResult -> {
                                if (cacheResult.isHit()) {
                                    // 缓存命中，直接返回
                                    return CompletableFuture.completedFuture(
                                            createCachedResponse(cacheResult, traceId)
                                    );
                                }
                                
                                // 2. 意图路由
                                return routeIntent(query, traceId)
                                        .thenCompose(routeResult -> {
                                            // 3. 获取阅读进度
                                            return getReadingProgress(bookId, traceId)
                                                    .thenCompose(progress -> {
                                                        // 4. 检索上下文
                                                        return retrieveContext(query, bookId, progress, traceId)
                                                                .thenCompose(context -> {
                                                                    // 5. 生成响应
                                                                    return generateResponse(
                                                                            query, bookId, routeResult, 
                                                                            progress, context, traceId
                                                                    );
                                                                });
                                                    });
                                        });
                            })
                            .thenAccept(response -> {
                                // 发送响应块
                                sendResponseChunks(response, sink);
                            })
                            .exceptionally(error -> {
                                log.error("处理流式查询失败", error);
                                sink.error(error);
                                return null;
                            });
                    
                } catch (Exception e) {
                    log.error("处理流式查询异常", e);
                    sink.error(e);
                }
            });
        });
    }
    
    /**
     * 检查语义缓存
     */
    private CompletableFuture<SemanticCacheService.CacheResult> checkSemanticCache(
            String query, Long bookId, String traceId) {
        
        return CompletableFuture.supplyAsync(() -> {
            long startTime = System.currentTimeMillis();
            
            try {
                // 生成查询向量
                List<Float> queryEmbedding = embeddingService.generateEmbedding(query);
                
                // 查询缓存
                SemanticCacheService.CacheResult cacheResult = 
                        semanticCacheService.queryCache(query, queryEmbedding).get();
                
                long duration = System.currentTimeMillis() - startTime;
                
                if (cacheResult.isHit()) {
                    log.info("语义缓存命中 - query: {}, similarity: {}", 
                            query, cacheResult.getSimilarity());
                    
                    // 记录缓存命中
                    observability.addTraceEvent(traceId, "cache", "semantic_cache_hit", Map.of(
                            "similarity", cacheResult.getSimilarity(),
                            "duration_ms", duration
                    ));
                    
                    // 更新命中次数
                    semanticCacheService.incrementHitCount(query, bookId);
                } else {
                    observability.addTraceEvent(traceId, "cache", "semantic_cache_miss", Map.of(
                            "duration_ms", duration
                    ));
                }
                
                return cacheResult;
                
            } catch (Exception e) {
                log.error("语义缓存检查失败", e);
                return SemanticCacheService.CacheResult.miss();
            }
        });
    }
    
    /**
     * 意图路由
     */
    private CompletableFuture<IntentRouterService.RouteResult> routeIntent(String query, String traceId) {
        return CompletableFuture.supplyAsync(() -> {
            long startTime = System.currentTimeMillis();
            
            IntentRouterService.RouteResult routeResult = intentRouterService.routeIntent(query);
            
            long duration = System.currentTimeMillis() - startTime;
            
            // 记录路由决策
            observability.recordRoutingDecision(
                    traceId,
                    routeResult.getIntent(),
                    routeResult.getConfidence(),
                    routeResult.isSuccess() ? "success" : "error"
            );
            
            // 更新会话状态
            sessionStateService.updateSessionState(
                    routeResult.getIntent(),
                    Map.of("last_query", query, "routing_confidence", routeResult.getConfidence())
            ).subscribe();
            
            log.debug("意图路由完成 - intent: {}, confidence: {}, duration: {}ms", 
                    routeResult.getIntent(), routeResult.getConfidence(), duration);
            
            return routeResult;
        });
    }
    
    /**
     * 获取阅读进度
     */
    private CompletableFuture<Map<String, Object>> getReadingProgress(Long bookId, String traceId) {
        return CompletableFuture.supplyAsync(() -> {
            long startTime = System.currentTimeMillis();
            
            try {
                // 调用进度感知工具
                AgentTool.ToolContext toolContext = AgentTool.ToolContext.create(
                        null, bookId, null
                );
                
                AgentTool.ToolResult result = progressAwareTool.execute(
                        Map.of("book_id", bookId, "include_stats", true),
                        toolContext
                );
                
                long duration = System.currentTimeMillis() - startTime;
                
                if (result.isSuccess()) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> progressData = (Map<String, Object>) result.getData();
                    
                    // 记录工具调用
                    observability.recordToolCall(
                            traceId,
                            "progress_aware_reader",
                            Map.of("book_id", bookId),
                            progressData,
                            duration,
                            true
                    );
                    
                    log.debug("获取阅读进度完成 - bookId: {}, duration: {}ms", bookId, duration);
                    
                    return progressData;
                } else {
                    throw new RuntimeException("获取阅读进度失败: " + result.getError());
                }
                
            } catch (Exception e) {
                log.error("获取阅读进度失败", e);
                return Map.of("error", e.getMessage());
            }
        });
    }
    
    /**
     * 检索上下文
     */
    private CompletableFuture<List<Map<String, Object>>> retrieveContext(
            String query, Long bookId, Map<String, Object> progress, String traceId) {
        
        return CompletableFuture.supplyAsync(() -> {
            long startTime = System.currentTimeMillis();
            
            try {
                // 获取当前页码
                @SuppressWarnings("unchecked")
                Map<String, Object> progressInfo = (Map<String, Object>) progress.get("progress");
                Integer currentPage = progressInfo != null ? 
                        (Integer) progressInfo.get("currentPage") : 1;
                
                // 调用混合检索工具
                AgentTool.ToolContext toolContext = AgentTool.ToolContext.create(
                        null, bookId, currentPage
                );
                
                AgentTool.ToolResult result = hybridRetrievalTool.execute(
                        Map.of("query", query, "book_id", bookId, "max_results", 5),
                        toolContext
                );
                
                long duration = System.currentTimeMillis() - startTime;
                
                if (result.isSuccess()) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> retrievalData = (Map<String, Object>) result.getData();
                    
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> results = (List<Map<String, Object>>) 
                            retrievalData.get("results");
                    
                    // 记录检索结果
                    observability.recordRetrieval(
                            traceId,
                            "hybrid",
                            results,
                            duration
                    );
                    
                    log.debug("上下文检索完成 - results: {}, duration: {}ms", 
                            results.size(), duration);
                    
                    return results;
                } else {
                    throw new RuntimeException("上下文检索失败: " + result.getError());
                }
                
            } catch (Exception e) {
                log.error("上下文检索失败", e);
                return Collections.emptyList();
            }
        });
    }
    
    /**
     * 生成响应
     */
    private CompletableFuture<ResponseData> generateResponse(
            String query, Long bookId, IntentRouterService.RouteResult routeResult,
            Map<String, Object> progress, List<Map<String, Object>> context, String traceId) {
        
        return CompletableFuture.supplyAsync(() -> {
            long startTime = System.currentTimeMillis();
            
            try {
                // 1. 构建Prompt
                String prompt = buildPrompt(query, routeResult, progress, context);
                
                // 2. 调用LLM生成草稿
                Prompt llmPrompt = new Prompt(prompt);
                ChatResponse draftResponse = llmClient.callWithGracefulDegradation(
                        llmPrompt, 
                        Map.of("temperature", 0.7, "max_tokens", 500)
                );
                
                String draftContent = draftResponse.getResult().getOutput().getContent();
                
                // 修复点：由于未使用 llmDuration，此处直接省略或将其加入 trace
                long totalTimeSoFar = System.currentTimeMillis() - startTime;
                
                // 3. 多智能体对抗审查
                return criticSystem.performCritique(draftContent, extractContextTexts(context), query)
                        .thenCompose(criticResult -> {
                            if (criticResult.isPassed()) {
                                // 审查通过
                                long totalDuration = System.currentTimeMillis() - startTime;
                                
                                // 记录审查结果
                                observability.recordCritique(
                                        traceId,
                                        "multi_agent",
                                        true,
                                        criticResult.getOverallConfidence(),
                                        criticResult.getIssues()
                                );
                                
                                // 保存到语义缓存
                                saveToSemanticCache(query, draftContent, bookId);
                                
                                // 保存到记忆
                                memoryService.saveConversation("user", query).subscribe();
                                memoryService.saveConversation("assistant", draftContent).subscribe();
                                
                                log.info("响应生成完成 - duration: {}ms, confidence: {}", 
                                        totalDuration, criticResult.getOverallConfidence());
                                
                                return CompletableFuture.completedFuture(
                                        new ResponseData(draftContent, context, traceId, totalDuration)
                                );
                                
                            } else {
                                // 审查不通过，需要重新生成或使用备选方案
                                log.warn("多智能体审查未通过 - issues: {}", criticResult.getIssues());
                                
                                // 使用备选方案：返回检索到的相关内容
                                String fallbackResponse = generateFallbackResponse(context);
                                
                                return CompletableFuture.completedFuture(
                                        new ResponseData(fallbackResponse, context, traceId, 
                                                System.currentTimeMillis() - startTime)
                                );
                            }
                        })
                        .get();
                
            } catch (Exception e) {
                log.error("生成响应失败", e);
                throw new RuntimeException("生成响应失败", e);
            }
        });
    }
    
    /**
     * 构建Prompt
     */
    private String buildPrompt(String query, IntentRouterService.RouteResult routeResult,
                              Map<String, Object> progress, List<Map<String, Object>> context) {
        
        // 根据意图选择不同的Prompt模板
        String template = selectPromptTemplate(routeResult.getIntent());
        
        // 构建上下文文本
        String contextText = buildContextText(context);
        
        // 构建进度信息
        String progressText = buildProgressText(progress);
        
        // 构建Prompt
        PromptTemplate promptTemplate = new PromptTemplate(template);
        return promptTemplate.create(Map.of(
                "query", query,
                "context", contextText,
                "progress", progressText,
                "intent", routeResult.getIntent()
        )).getContents();
    }
    
    /**
     * 选择Prompt模板
     */
    private String selectPromptTemplate(String intent) {
        return switch (intent) {
            case "fact_checker" -> """
                    你是一个事实检查官，请基于以下上下文准确回答用户的问题。
                    
                    用户问题：{query}
                    
                    阅读进度：{progress}
                    
                    相关上下文：
                    {context}
                    
                    要求：
                    1. 严格基于上下文回答，不要添加上下文之外的信息
                    2. 如果上下文没有相关信息，请明确说明
                    3. 回答要简洁准确，控制在100字以内
                    4. 在回答末尾标注信息来源，格式为【来源：上下文X】
                    """;
                    
            case "logic_analyzer" -> """
                    你是一个逻辑推演家，请基于以下上下文进行逻辑分析和推理。
                    
                    用户问题：{query}
                    
                    阅读进度：{progress}
                    
                    相关上下文：
                    {context}
                    
                    要求：
                    1. 先进行逻辑思考，用<thought>标签包裹思考过程
                    2. 基于思考结果给出推理结论
                    3. 可以适当进行合理的推测，但要说明是推测
                    4. 保持逻辑严密，避免跳跃
                    """;
                    
            case "empathy_companion" -> """
                    你是一个共情伴读，请理解用户的感受并进行情感回应。
                    
                    用户问题：{query}
                    
                    阅读进度：{progress}
                    
                    相关上下文：
                    {context}
                    
                    要求：
                    1. 先理解用户的情绪和感受
                    2. 进行情感共鸣和安抚
                    3. 提出开放式问题引导进一步讨论
                    4. 保持温暖、支持的语气
                    """;
                    
            default -> """
                    你是一个专业的阅读陪练，请基于以下上下文回答用户的问题。
                    
                    用户问题：{query}
                    
                    阅读进度：{progress}
                    
                    相关上下文：
                    {context}
                    
                    要求：
                    1. 基于上下文进行有深度的回答
                    2. 保持专业但友好的语气
                    3. 可以适当扩展相关知识
                    4. 鼓励用户分享更多想法
                    """;
        };
    }
    
    /**
     * 构建上下文文本
     */
    private String buildContextText(List<Map<String, Object>> context) {
        if (context == null || context.isEmpty()) {
            return "暂无相关上下文。";
        }
        
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < context.size(); i++) {
            Map<String, Object> result = context.get(i);
            sb.append("【上下文").append(i + 1).append("】");
            sb.append(result.get("content")).append("\n");
        }
        
        return sb.toString();
    }
    
    /**
     * 构建进度文本
     */
    private String buildProgressText(Map<String, Object> progress) {
        if (progress == null || progress.isEmpty()) {
            return "阅读进度未知";
        }
        
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> progressInfo = (Map<String, Object>) progress.get("progress");
            
            if (progressInfo != null) {
                Integer currentPage = (Integer) progressInfo.get("currentPage");
                Integer totalPages = (Integer) progressInfo.get("totalPages");
                Double percentage = (Double) progressInfo.get("progressPercentage");
                
                if (currentPage != null && totalPages != null) {
                    return String.format("已阅读到第 %d/%d 页（%.1f%%）", 
                            currentPage, totalPages, percentage != null ? percentage : 0.0);
                }
            }
        } catch (Exception e) {
            log.warn("构建进度文本失败", e);
        }
        
        return "阅读进度信息不完整";
    }
    
    /**
     * 提取上下文文本
     */
    private List<String> extractContextTexts(List<Map<String, Object>> context) {
        List<String> texts = new ArrayList<>();
        for (Map<String, Object> result : context) {
            Object content = result.get("content");
            if (content instanceof String) {
                texts.add((String) content);
            }
        }
        return texts;
    }
    
    /**
     * 保存到语义缓存
     */
    private void saveToSemanticCache(String query, String response, Long bookId) {
        CompletableFuture.runAsync(() -> {
            try {
                List<Float> queryEmbedding = embeddingService.generateEmbedding(query);
                semanticCacheService.saveToCache(query, response, queryEmbedding, bookId);
            } catch (Exception e) {
                log.error("保存到语义缓存失败", e);
            }
        });
    }
    
    /**
     * 生成备选响应
     */
    private String generateFallbackResponse(List<Map<String, Object>> context) {
        if (context.isEmpty()) {
            return "抱歉，我暂时无法回答这个问题。建议您直接阅读相关章节。";
        }
        
        StringBuilder sb = new StringBuilder();
        sb.append("根据相关上下文，我为您找到以下信息：\n\n");
        
        for (int i = 0; i < Math.min(3, context.size()); i++) {
            Map<String, Object> result = context.get(i);
            sb.append(i + 1).append(". ").append(result.get("content")).append("\n\n");
        }
        
        sb.append("建议您结合这些信息进行思考。");
        
        return sb.toString();
    }
    
    /**
     * 创建缓存响应
     */
    private ResponseData createCachedResponse(SemanticCacheService.CacheResult cacheResult, String traceId) {
        return new ResponseData(
                cacheResult.getAnswer(),
                Collections.emptyList(),
                traceId,
                0
        );
    }
    
    /**
     * 发送响应块
     * 修复点：将 FluxSink<StreamingResponse.Chunk> 改为 FluxSink<Chunk>
     */
    private void sendResponseChunks(ResponseData responseData, 
                                   FluxSink<Chunk> sink) {
        // 简化实现：将响应拆分为多个块
        String content = responseData.getContent();
        int chunkSize = 100;
        
        for (int i = 0; i < content.length(); i += chunkSize) {
            int end = Math.min(i + chunkSize, content.length());
            String chunkText = content.substring(i, end);
            boolean isFinal = end == content.length();
            
            // 修复点：显式引用当前类内部的 Chunk 类
            Chunk responseChunk = new Chunk();
            responseChunk.setContent(chunkText);
            responseChunk.setFinal(isFinal);
            
            // 修复引用列表到 Map 的转换，以匹配 Chunk 的 citations 字段
            Map<String, Object> citationMap = new HashMap<>();
            citationMap.put("sources", responseData.getCitations());
            responseChunk.setCitations(citationMap);
            
            sink.next(responseChunk);
            
            if (isFinal) {
                sink.complete();
            }
        }
    }
    
    /**
     * 响应数据类
     */
    @lombok.Data
    private static class ResponseData {
        private final String content;
        private final List<Map<String, Object>> citations;
        private final String traceId;
        private final long durationMs;
    }
    
    /**
     * 流式响应块类
     */
    @lombok.Data
    public static class Chunk {
        private String content;
        private boolean isFinal;
        private Map<String, Object> citations;
    }
}