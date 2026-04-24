package com.booksphere.readingpartner.critic;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 多智能体对抗审查系统
 * 解决单体Agent自我纠错能力差、容易产生事实幻觉的问题
 * 主Agent生成草稿后，交由Critic Agent对照RAG召回的原文进行"挑刺"
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MultiAgentCriticSystem {
    
    private final ChatClient chatClient;
    
    // 审查线程池
    private final ExecutorService criticExecutor = Executors.newFixedThreadPool(3);
    
    // 审查配置
    private static final double FACT_CHECK_THRESHOLD = 0.8;
    private static final double CONSISTENCY_THRESHOLD = 0.7;
    private static final int MAX_CRITIC_RETRIES = 2;
    
    /**
     * 执行多智能体对抗审查
     * 
     * @param draftResponse 主Agent生成的草稿
     * @param retrievedContext RAG检索的上下文
     * @param query 用户原始查询
     * @return 审查结果
     */
    public CompletableFuture<CriticResult> performCritique(String draftResponse, 
                                                          List<String> retrievedContext,
                                                          String query) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                log.info("开始多智能体对抗审查 - query: {}, contextSize: {}", 
                        query, retrievedContext.size());
                
                // 1. 事实检查官
                FactCheckResult factCheck = performFactCheck(draftResponse, retrievedContext);
                
                // 2. 一致性审查官
                ConsistencyCheckResult consistencyCheck = performConsistencyCheck(draftResponse, retrievedContext);
                
                // 3. 逻辑审查官
                LogicCheckResult logicCheck = performLogicCheck(draftResponse, query, retrievedContext);
                
                // 4. 综合评估
                CriticResult finalResult = synthesizeResults(factCheck, consistencyCheck, logicCheck);
                
                log.info("多智能体审查完成 - passed: {}, confidence: {}", 
                        finalResult.isPassed(), finalResult.getOverallConfidence());
                
                return finalResult;
                
            } catch (Exception e) {
                log.error("多智能体审查失败", e);
                return CriticResult.error("审查失败: " + e.getMessage());
            }
        }, criticExecutor);
    }
    
    /**
     * 执行事实检查
     */
    private FactCheckResult performFactCheck(String draftResponse, List<String> retrievedContext) {
        try {
            String contextText = String.join("\n", retrievedContext);
            
            String promptTemplate = """
                    你是一个严格的事实检查官。请检查以下AI回答中的事实准确性。
                    
                    【检索到的原文上下文】：
                    {context}
                    
                    【AI生成的回答】：
                    {response}
                    
                    请执行以下检查：
                    1. 找出回答中与原文矛盾的事实
                    2. 找出回答中添加的原文中没有的信息
                    3. 评估整体事实准确性（0-1分）
                    
                    请严格按照以下JSON格式回复：
                    {
                      "fact_accuracy_score": 0.0,
                      "contradictions": ["矛盾点1", "矛盾点2"],
                      "hallucinations": ["幻觉内容1", "幻觉内容2"],
                      "verdict": "通过/不通过",
                      "reason": "简要说明理由"
                    }
                    """;
            
            PromptTemplate template = new PromptTemplate(promptTemplate);
            Prompt prompt = template.create(Map.of(
                    "context", contextText,
                    "response", draftResponse
            ));
            
            ChatResponse response = chatClient.prompt(prompt)
                    .call()
                    .chatResponse();
            
            String criticResponse = response.getResult().getOutput().getContent();
            
            // 解析响应
            return parseFactCheckResponse(criticResponse);
            
        } catch (Exception e) {
            log.error("事实检查失败", e);
            return FactCheckResult.error();
        }
    }
    
    /**
     * 执行一致性检查
     */
    private ConsistencyCheckResult performConsistencyCheck(String draftResponse, List<String> retrievedContext) {
        try {
            String contextText = String.join("\n", retrievedContext);
            
            String promptTemplate = """
                    你是一个一致性审查官。请检查AI回答与上下文的一致性。
                    
                    【检索到的原文上下文】：
                    {context}
                    
                    【AI生成的回答】：
                    {response}
                    
                    请检查：
                    1. 回答是否与上下文在逻辑上一致
                    2. 回答是否保持了上下文的语气和风格
                    3. 回答是否有自相矛盾之处
                    4. 评估整体一致性（0-1分）
                    
                    请严格按照以下JSON格式回复：
                    {
                      "consistency_score": 0.0,
                      "inconsistencies": ["不一致点1", "不一致点2"],
                      "style_deviations": ["风格偏差1", "风格偏差2"],
                      "self_contradictions": ["自相矛盾点1", "自相矛盾点2"],
                      "verdict": "通过/不通过"
                    }
                    """;
            
            PromptTemplate template = new PromptTemplate(promptTemplate);
            Prompt prompt = template.create(Map.of(
                    "context", contextText,
                    "response", draftResponse
            ));
            
            ChatResponse response = chatClient.prompt(prompt)
                    .call()
                    .chatResponse();
            
            String criticResponse = response.getResult().getOutput().getContent();
            
            // 解析响应
            return parseConsistencyResponse(criticResponse);
            
        } catch (Exception e) {
            log.error("一致性检查失败", e);
            return ConsistencyCheckResult.error();
        }
    }
    
    /**
     * 执行逻辑检查
     */
    private LogicCheckResult performLogicCheck(String draftResponse, String query, 
                                              List<String> retrievedContext) {
        try {
            String contextText = String.join("\n", retrievedContext);
            
            String promptTemplate = """
                    你是一个逻辑审查官。请检查AI回答的逻辑合理性。
                    
                    【用户原始问题】：
                    {query}
                    
                    【检索到的原文上下文】：
                    {context}
                    
                    【AI生成的回答】：
                    {response}
                    
                    请检查：
                    1. 回答是否直接回答了用户的问题
                    2. 推理过程是否逻辑严密
                    3. 是否有逻辑跳跃或缺失的推理步骤
                    4. 评估整体逻辑合理性（0-1分）
                    
                    请严格按照以下JSON格式回复：
                    {
                      "logic_score": 0.0,
                      "relevance_to_query": "相关/不相关",
                      "logical_gaps": ["逻辑缺口1", "逻辑缺口2"],
                      "reasoning_quality": "优秀/良好/一般/差",
                      "verdict": "通过/不通过"
                    }
                    """;
            
            PromptTemplate template = new PromptTemplate(promptTemplate);
            Prompt prompt = template.create(Map.of(
                    "query", query,
                    "context", contextText,
                    "response", draftResponse
            ));
            
            ChatResponse response = chatClient.prompt(prompt)
                    .call()
                    .chatResponse();
            
            String criticResponse = response.getResult().getOutput().getContent();
            
            // 解析响应
            return parseLogicResponse(criticResponse);
            
        } catch (Exception e) {
            log.error("逻辑检查失败", e);
            return LogicCheckResult.error();
        }
    }
    
    /**
     * 综合评估结果
     */
    private CriticResult synthesizeResults(FactCheckResult factCheck,
                                         ConsistencyCheckResult consistencyCheck,
                                         LogicCheckResult logicCheck) {
        
        // 计算总体置信度
        double overallConfidence = (factCheck.getScore() * 0.4) +
                                  (consistencyCheck.getScore() * 0.3) +
                                  (logicCheck.getScore() * 0.3);
        
        // 检查是否通过
        boolean passed = factCheck.isPassed() && 
                        consistencyCheck.isPassed() && 
                        logicCheck.isPassed() &&
                        overallConfidence >= 0.7;
        
        // 收集所有问题
        StringBuilder issues = new StringBuilder();
        if (!factCheck.getContradictions().isEmpty()) {
            issues.append("事实矛盾: ").append(String.join("; ", factCheck.getContradictions())).append("\n");
        }
        if (!factCheck.getHallucinations().isEmpty()) {
            issues.append("幻觉内容: ").append(String.join("; ", factCheck.getHallucinations())).append("\n");
        }
        if (!consistencyCheck.getInconsistencies().isEmpty()) {
            issues.append("不一致点: ").append(String.join("; ", consistencyCheck.getInconsistencies())).append("\n");
        }
        if (!logicCheck.getLogicalGaps().isEmpty()) {
            issues.append("逻辑缺口: ").append(String.join("; ", logicCheck.getLogicalGaps())).append("\n");
        }
        
        return CriticResult.builder()
                .passed(passed)
                .overallConfidence(overallConfidence)
                .factCheck(factCheck)
                .consistencyCheck(consistencyCheck)
                .logicCheck(logicCheck)
                .issues(issues.toString())
                .suggestedImprovements(generateImprovements(factCheck, consistencyCheck, logicCheck))
                .build();
    }
    
    /**
     * 生成改进建议
     */
    private String generateImprovements(FactCheckResult factCheck,
                                       ConsistencyCheckResult consistencyCheck,
                                       LogicCheckResult logicCheck) {
        StringBuilder improvements = new StringBuilder();
        
        if (factCheck.getScore() < FACT_CHECK_THRESHOLD) {
            improvements.append("1. 加强事实核查，避免与原文矛盾\n");
            improvements.append("2. 减少幻觉内容，严格基于上下文回答\n");
        }
        
        if (consistencyCheck.getScore() < CONSISTENCY_THRESHOLD) {
            improvements.append("3. 保持与上下文一致的语气和风格\n");
            improvements.append("4. 避免自相矛盾的表述\n");
        }
        
        if (!logicCheck.isRelevantToQuery()) {
            improvements.append("5. 确保直接回答用户的问题\n");
        }
        
        if (!logicCheck.getLogicalGaps().isEmpty()) {
            improvements.append("6. 完善推理过程，填补逻辑缺口\n");
        }
        
        return improvements.toString();
    }
    
    /**
     * 解析事实检查响应
     */
    private FactCheckResult parseFactCheckResponse(String response) {
        try {
            // 简化解析，实际应该使用JSON解析
            double score = extractScore(response, "fact_accuracy_score");
            boolean passed = response.contains("\"verdict\": \"通过\"") || score >= FACT_CHECK_THRESHOLD;
            
            List<String> contradictions = extractList(response, "contradictions");
            List<String> hallucinations = extractList(response, "hallucinations");
            
            return FactCheckResult.builder()
                    .score(score)
                    .passed(passed)
                    .contradictions(contradictions)
                    .hallucinations(hallucinations)
                    .build();
            
        } catch (Exception e) {
            log.error("解析事实检查响应失败", e);
            return FactCheckResult.error();
        }
    }
    
    /**
     * 解析一致性检查响应
     */
    private ConsistencyCheckResult parseConsistencyResponse(String response) {
        try {
            double score = extractScore(response, "consistency_score");
            boolean passed = response.contains("\"verdict\": \"通过\"") || score >= CONSISTENCY_THRESHOLD;
            
            List<String> inconsistencies = extractList(response, "inconsistencies");
            List<String> styleDeviations = extractList(response, "style_deviations");
            List<String> selfContradictions = extractList(response, "self_contradictions");
            
            return ConsistencyCheckResult.builder()
                    .score(score)
                    .passed(passed)
                    .inconsistencies(inconsistencies)
                    .styleDeviations(styleDeviations)
                    .selfContradictions(selfContradictions)
                    .build();
            
        } catch (Exception e) {
            log.error("解析一致性检查响应失败", e);
            return ConsistencyCheckResult.error();
        }
    }
    
    /**
     * 解析逻辑检查响应
     */
    private LogicCheckResult parseLogicResponse(String response) {
        try {
            double score = extractScore(response, "logic_score");
            boolean passed = response.contains("\"verdict\": \"通过\"");
            boolean relevant = response.contains("\"relevance_to_query\": \"相关\"");
            
            List<String> logicalGaps = extractList(response, "logical_gaps");
            String reasoningQuality = extractValue(response, "reasoning_quality");
            
            return LogicCheckResult.builder()
                    .score(score)
                    .passed(passed)
                    .relevantToQuery(relevant)
                    .logicalGaps(logicalGaps)
                    .reasoningQuality(reasoningQuality)
                    .build();
            
        } catch (Exception e) {
            log.error("解析逻辑检查响应失败", e);
            return LogicCheckResult.error();
        }
    }
    
    /**
     * 提取分数
     */
    private double extractScore(String response, String key) {
        try {
            String pattern = "\"" + key + "\":\\s*([0-9]*\\.?[0-9]+)";
            java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern);
            java.util.regex.Matcher m = p.matcher(response);
            
            if (m.find()) {
                return Double.parseDouble(m.group(1));
            }
        } catch (Exception e) {
            log.warn("提取分数失败 - key: {}, response: {}", key, response);
        }
        
        return 0.5; // 默认值
    }
    
    /**
     * 提取列表
     */
    private List<String> extractList(String response, String key) {
        try {
            String pattern = "\"" + key + "\":\\s*\\[([^\\]]+)\\]";
            java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern);
            java.util.regex.Matcher m = p.matcher(response);
            
            if (m.find()) {
                String listStr = m.group(1);
                return java.util.Arrays.asList(listStr.split(",\\s*"));
            }
        } catch (Exception e) {
            log.warn("提取列表失败 - key: {}, response: {}", key, response);
        }
        
        return java.util.Collections.emptyList();
    }
    
    /**
     * 提取值
     */
    private String extractValue(String response, String key) {
        try {
            String pattern = "\"" + key + "\":\\s*\"([^\"]+)\"";
            java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern);
            java.util.regex.Matcher m = p.matcher(response);
            
            if (m.find()) {
                return m.group(1);
            }
        } catch (Exception e) {
            log.warn("提取值失败 - key: {}, response: {}", key, response);
        }
        
        return "未知";
    }
    
    /**
     * 事实检查结果
     */
    @lombok.Builder
    @lombok.Data
    public static class FactCheckResult {
        private double score;
        private boolean passed;
        private java.util.List<String> contradictions;
        private java.util.List<String> hallucinations;
        
        public static FactCheckResult error() {
            return FactCheckResult.builder()
                    .score(0.0)
                    .passed(false)
                    .contradictions(java.util.Collections.emptyList())
                    .hallucinations(java.util.Collections.emptyList())
                    .build();
        }
    }
    
    /**
     * 一致性检查结果
     */
    @lombok.Builder
    @lombok.Data
    public static class ConsistencyCheckResult {
        private double score;
        private boolean passed;
        private java.util.List<String> inconsistencies;
        private java.util.List<String> styleDeviations;
        private java.util.List<String> selfContradictions;
        
        public static ConsistencyCheckResult error() {
            return ConsistencyCheckResult.builder()
                    .score(0.0)
                    .passed(false)
                    .inconsistencies(java.util.Collections.emptyList())
                    .styleDeviations(java.util.Collections.emptyList())
                    .selfContradictions(java.util.Collections.emptyList())
                    .build();
        }
    }
    
    /**
     * 逻辑检查结果
     */
    @lombok.Builder
    @lombok.Data
    public static class LogicCheckResult {
        private double score;
        private boolean passed;
        private boolean relevantToQuery;
        private java.util.List<String> logicalGaps;
        private String reasoningQuality;
        
        public static LogicCheckResult error() {
            return LogicCheckResult.builder()
                    .score(0.0)
                    .passed(false)
                    .relevantToQuery(false)
                    .logicalGaps(java.util.Collections.emptyList())
                    .reasoningQuality("错误")
                    .build();
        }
    }
    
    /**
     * 审查最终结果
     */
    @lombok.Builder
    @lombok.Data
    public static class CriticResult {
        private boolean passed;
        private double overallConfidence;
        private FactCheckResult factCheck;
        private ConsistencyCheckResult consistencyCheck;
        private LogicCheckResult logicCheck;
        private String issues;
        private String suggestedImprovements;
        
        public static CriticResult error(String error) {
            return CriticResult.builder()
                    .passed(false)
                    .overallConfidence(0.0)
                    .issues(error)
                    .build();
        }
    }
}