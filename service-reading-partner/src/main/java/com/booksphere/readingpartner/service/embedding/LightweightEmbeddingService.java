package com.booksphere.readingpartner.service.embedding;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 轻量级Embedding服务
 * 使用BGE-small-zh等轻量模型进行向量化
 * 用于语义缓存和意图路由
 */
@Slf4j
@Service
public class LightweightEmbeddingService {
    
    // 预设意图池的Embedding缓存
    private final Map<String, List<Float>> intentEmbeddings = new ConcurrentHashMap<>();
    
    // 初始化预设意图
    public LightweightEmbeddingService() {
        initializeIntentEmbeddings();
    }
    
    /**
     * 生成文本的Embedding向量
     * TODO: 实际应该调用BGE-small-zh等轻量模型
     * 
     * @param text 输入文本
     * @return 384维的Embedding向量
     */
    public List<Float> generateEmbedding(String text) {
        log.debug("生成Embedding - text: {}", text);
        
        // 模拟轻量级Embedding生成
        // 实际项目中应该调用本地部署的BGE-small-zh模型
        return generateMockEmbedding(text, 384);
    }
    
    /**
     * 计算余弦相似度
     */
    public double cosineSimilarity(List<Float> vec1, List<Float> vec2) {
        if (vec1.size() != vec2.size()) {
            throw new IllegalArgumentException("向量维度不一致");
        }
        
        double dotProduct = 0.0;
        double norm1 = 0.0;
        double norm2 = 0.0;
        
        for (int i = 0; i < vec1.size(); i++) {
            float v1 = vec1.get(i);
            float v2 = vec2.get(i);
            dotProduct += v1 * v2;
            norm1 += v1 * v1;
            norm2 += v2 * v2;
        }
        
        if (norm1 == 0.0 || norm2 == 0.0) {
            return 0.0;
        }
        
        return dotProduct / (Math.sqrt(norm1) * Math.sqrt(norm2));
    }
    
    /**
     * 意图匹配
     * 与预设意图池进行相似度计算
     * 
     * @param queryEmbedding 查询向量
     * @return 匹配的意图和相似度
     */
    public IntentMatchResult matchIntent(List<Float> queryEmbedding) {
        String bestIntent = null;
        double bestSimilarity = 0.0;
        
        for (Map.Entry<String, List<Float>> entry : intentEmbeddings.entrySet()) {
            double similarity = cosineSimilarity(queryEmbedding, entry.getValue());
            
            if (similarity > bestSimilarity) {
                bestSimilarity = similarity;
                bestIntent = entry.getKey();
            }
        }
        
        return new IntentMatchResult(bestIntent, bestSimilarity);
    }
    
    /**
     * 批量生成Embedding
     */
    public List<List<Float>> batchGenerateEmbedding(List<String> texts) {
        List<List<Float>> embeddings = new ArrayList<>();
        for (String text : texts) {
            embeddings.add(generateEmbedding(text));
        }
        return embeddings;
    }
    
    /**
     * 初始化预设意图池
     */
    private void initializeIntentEmbeddings() {
        // 事实查询意图
        List<String> factIntents = List.of(
                "什么是", "谁发明了", "什么时候", "在哪里", "为什么",
                "如何", "多少", "哪个", "什么是", "解释一下"
        );
        
        // 逻辑推演意图
        List<String> logicIntents = List.of(
                "如果...那么", "因为...所以", "虽然...但是", "不仅...而且",
                "分析", "比较", "推理", "预测", "假设", "论证"
        );
        
        // 情感闲聊意图
        List<String> chatIntents = List.of(
                "感觉", "心情", "喜欢", "讨厌", "开心", "难过",
                "分享", "聊聊", "你觉得", "我认为", "我感受到"
        );
        
        // 为每个意图生成代表性Embedding
        for (String intent : factIntents) {
            intentEmbeddings.put("fact_" + intent, generateEmbedding(intent));
        }
        
        for (String intent : logicIntents) {
            intentEmbeddings.put("logic_" + intent, generateEmbedding(intent));
        }
        
        for (String intent : chatIntents) {
            intentEmbeddings.put("chat_" + intent, generateEmbedding(intent));
        }
        
        log.info("预设意图池初始化完成，共 {} 个意图", intentEmbeddings.size());
    }
    
    /**
     * 生成模拟Embedding
     */
    private List<Float> generateMockEmbedding(String text, int dimensions) {
        List<Float> embedding = new ArrayList<>(dimensions);
        
        // 基于文本hash生成确定性但随机的向量
        int hash = text.hashCode();
        
        for (int i = 0; i < dimensions; i++) {
            // 使用不同的种子生成每个维度的值
            long seed = hash * 31L + i * 17L;
            float value = (float) (Math.sin(seed) * 0.5);
            embedding.add(value);
        }
        
        return embedding;
    }
    
    /**
     * 意图匹配结果
     */
    public static class IntentMatchResult {
        private final String intent;
        private final double similarity;
        
        public IntentMatchResult(String intent, double similarity) {
            this.intent = intent;
            this.similarity = similarity;
        }
        
        public String getIntent() { return intent; }
        public double getSimilarity() { return similarity; }
        
        public boolean isMatched(double threshold) {
            return intent != null && similarity >= threshold;
        }
        
        @Override
        public String toString() {
            return String.format("IntentMatchResult{intent='%s', similarity=%.3f}", 
                    intent, similarity);
        }
    }
}