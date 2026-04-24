package com.booksphere.readingpartner.service.orchestration;

import com.booksphere.readingpartner.service.embedding.LightweightEmbeddingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 意图路由服务
 * 双路路由机制：轻量级Embedding匹配 + LLM兜底分类
 * 避免用昂贵的大模型处理简单请求
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IntentRouterService {
    
    private final LightweightEmbeddingService embeddingService;
    private final ChatClient chatClient;
    
    // 路由阈值
    private static final double EMBEDDING_MATCH_THRESHOLD = 0.85;
    private static final double LLM_CONFIDENCE_THRESHOLD = 0.7;
    
    /**
     * 路由用户意图
     * 
     * @param query 用户查询
     * @return 路由结果
     */
    public RouteResult routeIntent(String query) {
        log.debug("路由用户意图 - query: {}", query);
        
        // 第一路：轻量级Embedding匹配
        RouteResult embeddingResult = routeByEmbedding(query);
        
        if (embeddingResult.isConfident()) {
            log.info("Embedding路由命中 - query: {}, intent: {}, confidence: {}", 
                    query, embeddingResult.getIntent(), embeddingResult.getConfidence());
            return embeddingResult;
        }
        
        // 第二路：LLM兜底分类
        RouteResult llmResult = routeByLLM(query);
        
        if (llmResult.isConfident()) {
            log.info("LLM路由命中 - query: {}, intent: {}, confidence: {}", 
                    query, llmResult.getIntent(), llmResult.getConfidence());
            return llmResult;
        }
        
        // 默认路由到深度讨论
        log.info("路由到默认意图 - query: {}", query);
        return RouteResult.defaultResult();
    }
    
    /**
     * 基于Embedding的路由
     */
    private RouteResult routeByEmbedding(String query) {
        try {
            // 生成查询Embedding
            List<Float> queryEmbedding = embeddingService.generateEmbedding(query);
            
            // 匹配意图
            LightweightEmbeddingService.IntentMatchResult matchResult = 
                    embeddingService.matchIntent(queryEmbedding);
            
            if (matchResult.isMatched(EMBEDDING_MATCH_THRESHOLD)) {
                String intent = extractIntentCategory(matchResult.getIntent());
                return RouteResult.success(intent, matchResult.getSimilarity());
            }
            
            return RouteResult.lowConfidence();
            
        } catch (Exception e) {
            log.error("Embedding路由失败 - query: {}", query, e);
            return RouteResult.error();
        }
    }
    
    /**
     * 基于LLM的路由
     */
    private RouteResult routeByLLM(String query) {
        try {
            // 构建分类Prompt
            String promptTemplate = """
                    请分析用户的问题意图，从以下类别中选择最合适的一个：
                    
                    1. fact_checker - 事实查询：询问具体事实、定义、数据等
                    2. logic_analyzer - 逻辑推演：需要分析、推理、比较、预测等
                    3. empathy_companion - 情感共情：表达感受、寻求安慰、分享体验等
                    4. deep_discussion - 深度讨论：复杂问题需要深入探讨
                    
                    用户问题：{query}
                    
                    请严格按照以下JSON格式回复：
                    {
                      "intent": "选择的意图类别",
                      "confidence": 0.0-1.0之间的置信度,
                      "reason": "简要说明理由"
                    }
                    """;
            
            PromptTemplate template = new PromptTemplate(promptTemplate);
            Prompt prompt = template.create(Map.of("query", query));
            
            // 调用廉价LLM（如Qwen-Turbo）
            ChatResponse response = chatClient.prompt(prompt)
                    .call()
                    .chatResponse();
            
            String llmResponse = response.getResult().getOutput().getContent();
            
            // 解析LLM响应
            return parseLLMResponse(llmResponse);
            
        } catch (Exception e) {
            log.error("LLM路由失败 - query: {}", query, e);
            return RouteResult.error();
        }
    }
    
    /**
     * 解析LLM响应
     */
    private RouteResult parseLLMResponse(String llmResponse) {
        try {
            // 简化解析，实际应该使用JSON解析
            if (llmResponse.contains("\"intent\": \"fact_checker\"")) {
                return extractConfidence(llmResponse, "fact_checker");
            } else if (llmResponse.contains("\"intent\": \"logic_analyzer\"")) {
                return extractConfidence(llmResponse, "logic_analyzer");
            } else if (llmResponse.contains("\"intent\": \"empathy_companion\"")) {
                return extractConfidence(llmResponse, "empathy_companion");
            } else if (llmResponse.contains("\"intent\": \"deep_discussion\"")) {
                return extractConfidence(llmResponse, "deep_discussion");
            }
            
            return RouteResult.lowConfidence();
            
        } catch (Exception e) {
            log.error("解析LLM响应失败 - response: {}", llmResponse, e);
            return RouteResult.error();
        }
    }
    
    /**
     * 提取置信度
     */
    private RouteResult extractConfidence(String response, String intent) {
        try {
            // 简化提取，实际应该使用正则表达式或JSON解析
            if (response.contains("\"confidence\":")) {
                String confidenceStr = response.split("\"confidence\":")[1].split(",")[0].trim();
                double confidence = Double.parseDouble(confidenceStr);
                
                if (confidence >= LLM_CONFIDENCE_THRESHOLD) {
                    return RouteResult.success(intent, confidence);
                }
            }
            
            return RouteResult.lowConfidence();
            
        } catch (Exception e) {
            log.error("提取置信度失败 - response: {}", response, e);
            return RouteResult.lowConfidence();
        }
    }
    
    /**
     * 提取意图类别
     */
    private String extractIntentCategory(String intentKey) {
        if (intentKey.startsWith("fact_")) {
            return "fact_checker";
        } else if (intentKey.startsWith("logic_")) {
            return "logic_analyzer";
        } else if (intentKey.startsWith("chat_")) {
            return "empathy_companion";
        }
        return "deep_discussion";
    }
    
    /**
     * 路由结果类
     */
    public static class RouteResult {
        private final boolean success;
        private final String intent;
        private final double confidence;
        private final String error;
        
        private RouteResult(boolean success, String intent, double confidence, String error) {
            this.success = success;
            this.intent = intent;
            this.confidence = confidence;
            this.error = error;
        }
        
        public static RouteResult success(String intent, double confidence) {
            return new RouteResult(true, intent, confidence, null);
        }
        
        public static RouteResult lowConfidence() {
            return new RouteResult(false, null, 0.0, "置信度不足");
        }
        
        public static RouteResult error() {
            return new RouteResult(false, null, 0.0, "路由失败");
        }
        
        public static RouteResult defaultResult() {
            return new RouteResult(true, "deep_discussion", 0.5, null);
        }
        
        public boolean isSuccess() { return success; }
        public String getIntent() { return intent; }
        public double getConfidence() { return confidence; }
        public String getError() { return error; }
        
        public boolean isConfident() {
            return success && intent != null && confidence >= 0.5;
        }
        
        public boolean isFactChecker() {
            return "fact_checker".equals(intent);
        }
        
        public boolean isLogicAnalyzer() {
            return "logic_analyzer".equals(intent);
        }
        
        public boolean isEmpathyCompanion() {
            return "empathy_companion".equals(intent);
        }
        
        public boolean isDeepDiscussion() {
            return "deep_discussion".equals(intent);
        }
        
        @Override
        public String toString() {
            return String.format("RouteResult{success=%s, intent='%s', confidence=%.3f}", 
                    success, intent, confidence);
        }
    }
}