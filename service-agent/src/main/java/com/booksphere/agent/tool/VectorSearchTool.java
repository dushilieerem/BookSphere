package com.booksphere.agent.tool;

import io.qdrant.client.QdrantClient;
import io.qdrant.client.QdrantGrpcClient;
import io.qdrant.client.grpc.JsonWithInt;
import io.qdrant.client.grpc.Points;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 向量搜索工具
 * 执行层：原子工具之一
 * 根据设计规范：必须进行权限隔离，防止越权访问
 */
@Slf4j
@Component
@SuppressWarnings("null") // 忽略 Protobuf 生成代码的 @Nonnull 检查警告
public class VectorSearchTool {
    
    @Value("${qdrant.host:localhost}")
    private String qdrantHost;
    
    @Value("${qdrant.grpc-port:6334}")
    private int qdrantPort;
    
    /**
     * 搜索相似的历史对话
     * 关键：必须带上userId过滤，确保权限隔离
     * * @param userId 用户ID（用于权限过滤）
     * @param query 查询文本
     * @param limit 返回数量
     * @return 相似的历史对话列表
     */
    public List<String> searchSimilarDialogues(Long userId, String query, int limit) {
        log.info("搜索相似历史对话 - userId: {}, query: {}", userId, query);
        
        try (QdrantClient client = new QdrantClient(
                QdrantGrpcClient.newBuilder(qdrantHost, qdrantPort, false).build())) {
            
            // 1. 生成查询向量的Embedding（这里简化处理）
            // TODO: 实际应该调用Embedding模型生成向量
            List<Float> queryVector = generateMockEmbedding(query);
            
            // 2. 构建过滤条件：必须匹配当前用户ID
            // 这是企业级安全底线，防止用户A的对话泄露给用户B
            Points.Filter filter = Points.Filter.newBuilder()
                    .addMust(Points.Condition.newBuilder()
                            .setField(Points.FieldCondition.newBuilder()
                                    .setKey("user_id")
                                    .setMatch(Points.Match.newBuilder()
                                            .setInteger(userId)
                                            .build())
                                    .build())
                            .build())
                    .build();
            
            // 3. 执行向量搜索
            Points.SearchPoints searchRequest = Points.SearchPoints.newBuilder()
                    .setCollectionName("agent_dialogues")
                    .addAllVector(queryVector)
                    .setFilter(filter)
                    .setLimit(limit)
                    // 使用 WithPayloadSelector 包装布尔值
                    .setWithPayload(Points.WithPayloadSelector.newBuilder().setEnable(true).build())
                    .build();
            
            // searchAsync 返回的是 ListenableFuture<List<ScoredPoint>>
            List<Points.ScoredPoint> points = client.searchAsync(searchRequest).get();
            
            // 4. 处理搜索结果
            List<String> results = new ArrayList<>();
            for (Points.ScoredPoint point : points) {
                // Qdrant 的 Payload 是 JsonWithInt.Value 类型
                Map<String, JsonWithInt.Value> payload = point.getPayloadMap();
                JsonWithInt.Value dialogueVal = payload.get("dialogue");
                
                if (dialogueVal != null && dialogueVal.hasStringValue()) {
                    results.add(dialogueVal.getStringValue());
                }
            }
            
            log.info("找到 {} 条相似历史对话", results.size());
            return results;
            
        } catch (Exception e) {
            log.error("向量搜索失败 - userId: {}, query: {}", userId, query, e);
            return new ArrayList<>();
        }
    }
    
    /**
     * 搜索相关知识
     * * @param query 查询文本
     * @param limit 返回数量
     * @return 相关知识列表
     */
    public List<String> searchKnowledge(String query, int limit) {
        log.info("搜索相关知识 - query: {}", query);
        
        try (QdrantClient client = new QdrantClient(
                QdrantGrpcClient.newBuilder(qdrantHost, qdrantPort, false).build())) {
            
            // 生成查询向量
            List<Float> queryVector = generateMockEmbedding(query);
            
            // 搜索知识库（不需要用户过滤，因为知识是公共的）
            Points.SearchPoints searchRequest = Points.SearchPoints.newBuilder()
                    .setCollectionName("book_knowledge")
                    .addAllVector(queryVector)
                    .setLimit(limit)
                    .setWithPayload(Points.WithPayloadSelector.newBuilder().setEnable(true).build())
                    .build();
            
            List<Points.ScoredPoint> points = client.searchAsync(searchRequest).get();
            
            // 处理搜索结果
            List<String> results = new ArrayList<>();
            for (Points.ScoredPoint point : points) {
                Map<String, JsonWithInt.Value> payload = point.getPayloadMap();
                JsonWithInt.Value knowledgeVal = payload.get("content");
                
                if (knowledgeVal != null && knowledgeVal.hasStringValue()) {
                    results.add(knowledgeVal.getStringValue());
                }
            }
            
            log.info("找到 {} 条相关知识", results.size());
            return results;
            
        } catch (Exception e) {
            log.error("知识搜索失败 - query: {}", query, e);
            return new ArrayList<>();
        }
    }
    
    /**
     * 保存对话到向量数据库
     * 关键：必须保存userId作为元数据，用于后续权限过滤
     * * @param userId 用户ID
     * @param userMessage 用户消息
     * @param agentResponse Agent回复
     */
    public void saveDialogueToVectorDB(Long userId, String userMessage, String agentResponse) {
        log.info("保存对话到向量数据库 - userId: {}", userId);
        
        try (QdrantClient client = new QdrantClient(
                QdrantGrpcClient.newBuilder(qdrantHost, qdrantPort, false).build())) {
            
            // 1. 生成对话的Embedding向量
            String dialogue = "用户：" + userMessage + "\n助手：" + agentResponse;
            List<Float> dialogueVector = generateMockEmbedding(dialogue);
            
            // 2. 构建Payload（需要将数据包装为 JsonWithInt.Value 类型）
            Map<String, JsonWithInt.Value> payload = Map.of(
                    "user_id", JsonWithInt.Value.newBuilder().setIntegerValue(userId).build(),
                    "dialogue", JsonWithInt.Value.newBuilder().setStringValue(dialogue).build(),
                    "user_message", JsonWithInt.Value.newBuilder().setStringValue(userMessage).build(),
                    "agent_response", JsonWithInt.Value.newBuilder().setStringValue(agentResponse).build(),
                    "timestamp", JsonWithInt.Value.newBuilder().setIntegerValue(System.currentTimeMillis()).build()
            );
            
            // 3. 构建点数据，ID必须包装为 PointId，Vector也必须通过 Vectors 和 Vector 包装
            Points.PointStruct point = Points.PointStruct.newBuilder()
                    .setId(Points.PointId.newBuilder().setNum(System.currentTimeMillis()).build())
                    .setVectors(Points.Vectors.newBuilder()
                            .setVector(Points.Vector.newBuilder().addAllData(dialogueVector).build())
                            .build())
                    .putAllPayload(payload)
                    .build();
            
            // 4. 保存到向量数据库
            Points.UpsertPoints upsertRequest = Points.UpsertPoints.newBuilder()
                    .setCollectionName("agent_dialogues")
                    .addPoints(point)
                    .build();
            
            client.upsertAsync(upsertRequest).get();
            log.info("对话保存成功 - userId: {}", userId);
            
        } catch (Exception e) {
            log.error("保存对话到向量数据库失败 - userId: {}", userId, e);
        }
    }
    
    /**
     * 生成模拟的Embedding向量
     * TODO: 实际应该调用Embedding模型
     */
    private List<Float> generateMockEmbedding(String text) {
        // 生成384维的模拟向量
        List<Float> vector = new ArrayList<>(384);
        for (int i = 0; i < 384; i++) {
            vector.add((float) Math.random() * 2 - 1);  // 生成-1到1之间的随机数
        }
        return vector;
    }
}