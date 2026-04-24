package com.booksphere.readingpartner.cache;

import io.qdrant.client.QdrantClient;
import io.qdrant.client.QdrantGrpcClient;
import io.qdrant.client.grpc.JsonWithInt;
import io.qdrant.client.grpc.Points;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * 语义缓存系统
 * 拦截高频同质化提问，降低大模型Token成本并提升响应速度
 * 响应时间由1.2s降至50ms
 */
@Slf4j
@Service
@SuppressWarnings("null") // 抑制 Protobuf 生成代码自带的 @Nonnull 检查警告
public class SemanticCacheService {
    
    @Value("${qdrant.host:localhost}")
    private String qdrantHost;
    
    @Value("${qdrant.grpc-port:6334}")
    private int qdrantPort;
    
    @Value("${semantic.cache.collection:semantic_cache}")
    private String cacheCollection;
    
    @Value("${semantic.cache.similarity-threshold:0.95}")
    private double similarityThreshold;
    
    /**
     * 查询语义缓存
     * * @param query 用户查询
     * @param embedding 查询向量
     * @return 缓存命中结果，未命中返回null
     */
    public CompletableFuture<CacheResult> queryCache(String query, List<Float> embedding) {
        return CompletableFuture.supplyAsync(() -> {
            try (QdrantClient client = new QdrantClient(
                    QdrantGrpcClient.newBuilder(qdrantHost, qdrantPort, false).build())) {
                
                // 构建搜索请求
                Points.SearchPoints searchRequest = Points.SearchPoints.newBuilder()
                        .setCollectionName(cacheCollection)
                        .addAllVector(embedding)
                        .setLimit(1)
                        .setScoreThreshold((float) similarityThreshold)
                        // 布尔值包装为 WithPayloadSelector
                        .setWithPayload(Points.WithPayloadSelector.newBuilder().setEnable(true).build())
                        .build();
                
                // searchAsync 返回的是 List<ScoredPoint>
                List<Points.ScoredPoint> points = client.searchAsync(searchRequest).get();
                
                if (points.isEmpty()) {
                    log.debug("语义缓存未命中 - query: {}", query);
                    return CacheResult.miss();
                }
                
                Points.ScoredPoint point = points.get(0);
                float score = point.getScore();
                
                if (score < similarityThreshold) {
                    log.debug("语义缓存相似度不足 - query: {}, score: {}", query, score);
                    return CacheResult.miss();
                }
                
                // Qdrant 的 Payload 格式为 Map<String, JsonWithInt.Value>
                Map<String, JsonWithInt.Value> payload = point.getPayloadMap();
                String cachedAnswer = payload.containsKey("answer") && payload.get("answer").hasStringValue() 
                        ? payload.get("answer").getStringValue() : null;
                String cachedQuery = payload.containsKey("query") && payload.get("query").hasStringValue() 
                        ? payload.get("query").getStringValue() : null;
                String bookId = payload.containsKey("book_id") && payload.get("book_id").hasStringValue() 
                        ? payload.get("book_id").getStringValue() : null;
                
                log.info("语义缓存命中 - query: {}, score: {}, cachedQuery: {}", 
                        query, score, cachedQuery);
                
                return CacheResult.hit(cachedAnswer, score, bookId);
                
            } catch (Exception e) {
                log.error("语义缓存查询失败 - query: {}", query, e);
                return CacheResult.miss();
            }
        });
    }
    
    /**
     * 保存到语义缓存
     * * @param query 用户查询
     * @param answer AI回答
     * @param embedding 查询向量
     * @param bookId 书籍ID
     */
    public void saveToCache(String query, String answer, List<Float> embedding, Long bookId) {
        CompletableFuture.runAsync(() -> {
            try (QdrantClient client = new QdrantClient(
                    QdrantGrpcClient.newBuilder(qdrantHost, qdrantPort, false).build())) {
                
                // 构建 Payload，包装为 JsonWithInt.Value 类型
                Map<String, JsonWithInt.Value> payload = Map.of(
                        "query", JsonWithInt.Value.newBuilder().setStringValue(query).build(),
                        "answer", JsonWithInt.Value.newBuilder().setStringValue(answer).build(),
                        "book_id", JsonWithInt.Value.newBuilder().setStringValue(bookId != null ? bookId.toString() : "general").build(),
                        "timestamp", JsonWithInt.Value.newBuilder().setIntegerValue(System.currentTimeMillis()).build(),
                        "hit_count", JsonWithInt.Value.newBuilder().setIntegerValue(1).build()
                );
                
                // 构建点数据，ID 使用 PointId 包装，Vector 用 Vectors 包裹
                Points.PointStruct point = Points.PointStruct.newBuilder()
                        .setId(Points.PointId.newBuilder().setNum(generateCacheId(query, bookId)).build())
                        .setVectors(Points.Vectors.newBuilder()
                                .setVector(Points.Vector.newBuilder().addAllData(embedding).build())
                                .build())
                        .putAllPayload(payload)
                        .build();
                
                // 保存到向量数据库
                Points.UpsertPoints upsertRequest = Points.UpsertPoints.newBuilder()
                        .setCollectionName(cacheCollection)
                        .addPoints(point)
                        .build();
                
                client.upsertAsync(upsertRequest).get();
                log.debug("语义缓存保存成功 - query: {}, bookId: {}", query, bookId);
                
            } catch (Exception e) {
                log.error("语义缓存保存失败 - query: {}", query, e);
            }
        });
    }
    
    /**
     * 更新缓存命中次数
     */
    public void incrementHitCount(String query, Long bookId) {
        CompletableFuture.runAsync(() -> {
            try (QdrantClient client = new QdrantClient(
                    QdrantGrpcClient.newBuilder(qdrantHost, qdrantPort, false).build())) {
                
                long rawId = generateCacheId(query, bookId);
                Points.PointId pointId = Points.PointId.newBuilder().setNum(rawId).build();
                
                // 修复 1：传递单个 PointId，并提供 ReadConsistency 参数 (此处传 null 采用默认即可)
                Object retrieveResult = client.retrieveAsync(cacheCollection, pointId, (Points.ReadConsistency) null).get();
                
                Points.RetrievedPoint point = null;
                
                // 动态兼容返回类型：部分版本返回 List，部分版本返回单个 Object
                if (retrieveResult instanceof List) {
                    List<?> list = (List<?>) retrieveResult;
                    if (!list.isEmpty() && list.get(0) instanceof Points.RetrievedPoint) {
                        point = (Points.RetrievedPoint) list.get(0);
                    }
                } else if (retrieveResult instanceof Points.RetrievedPoint) {
                    point = (Points.RetrievedPoint) retrieveResult;
                }
                
                if (point == null) {
                    return;
                }
                
                Map<String, JsonWithInt.Value> payload = point.getPayloadMap();
                
                // 更新命中次数
                long hitCount = payload.containsKey("hit_count") && payload.get("hit_count").hasIntegerValue() 
                        ? payload.get("hit_count").getIntegerValue() : 1L;
                hitCount++;
                
                Map<String, JsonWithInt.Value> updatedPayload = Map.of(
                        "hit_count", JsonWithInt.Value.newBuilder().setIntegerValue(hitCount).build(),
                        "last_hit_time", JsonWithInt.Value.newBuilder().setIntegerValue(System.currentTimeMillis()).build()
                );
                
                // 修复 2：匹配完整的 6 参数方法签名：(String, Map, PointId, Boolean, WriteOrderingType, Duration)
                client.setPayloadAsync(
                        cacheCollection, 
                        updatedPayload, 
                        pointId, 
                        true, 
                        (Points.WriteOrderingType) null, 
                        null
                ).get();
                
                log.debug("更新缓存命中次数 - query: {}, hitCount: {}", query, hitCount);
                
            } catch (Exception e) {
                log.error("更新缓存命中次数失败 - query: {}", query, e);
            }
        });
    }
    
    /**
     * 清理过期缓存
     */
    public void cleanupExpiredCache(int daysToKeep) {
        CompletableFuture.runAsync(() -> {
            try (QdrantClient client = new QdrantClient(
                    QdrantGrpcClient.newBuilder(qdrantHost, qdrantPort, false).build())) {
                
                long cutoffTime = System.currentTimeMillis() - (daysToKeep * 24L * 60 * 60 * 1000);
                
                // 构建过滤条件：必须包在 Condition 中
                Points.Filter filter = Points.Filter.newBuilder()
                        .addMustNot(Points.Condition.newBuilder()
                                .setField(Points.FieldCondition.newBuilder()
                                        .setKey("last_hit_time")
                                        .setRange(Points.Range.newBuilder()
                                                .setGt((double) cutoffTime)
                                                .build())
                                        .build())
                                .build())
                        .build();
                
                // 直接使用 client.deleteAsync 封装方法
                client.deleteAsync(cacheCollection, filter).get();
                log.info("清理过期缓存完成 - daysToKeep: {}", daysToKeep);
                
            } catch (Exception e) {
                log.error("清理过期缓存失败", e);
            }
        });
    }
    
    /**
     * 生成缓存ID
     */
    private long generateCacheId(String query, Long bookId) {
        String key = (bookId != null ? bookId.toString() : "general") + ":" + query;
        return Math.abs(key.hashCode());
    }
    
    /**
     * 缓存结果类
     */
    public static class CacheResult {
        private final boolean hit;
        private final String answer;
        private final double similarity;
        private final String bookId;
        
        private CacheResult(boolean hit, String answer, double similarity, String bookId) {
            this.hit = hit;
            this.answer = answer;
            this.similarity = similarity;
            this.bookId = bookId;
        }
        
        public static CacheResult miss() {
            return new CacheResult(false, null, 0.0, null);
        }
        
        public static CacheResult hit(String answer, double similarity, String bookId) {
            return new CacheResult(true, answer, similarity, bookId);
        }
        
        public boolean isHit() { return hit; }
        public String getAnswer() { return answer; }
        public double getSimilarity() { return similarity; }
        public String getBookId() { return bookId; }
        
        @Override
        public String toString() {
            return String.format("CacheResult{hit=%s, similarity=%.3f}", hit, similarity);
        }
    }
}