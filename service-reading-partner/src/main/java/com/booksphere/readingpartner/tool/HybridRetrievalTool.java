package com.booksphere.readingpartner.tool;

import com.booksphere.readingpartner.context.UserContext;   
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.qdrant.client.QdrantClient;
import io.qdrant.client.QdrantGrpcClient;
import io.qdrant.client.grpc.JsonWithInt;
import io.qdrant.client.grpc.Points;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.neo4j.driver.Driver;
import org.neo4j.driver.Session;
import org.neo4j.driver.Result;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 图向量混合双路检索工具
 * 解决传统向量检索无法处理"多跳逻辑"的痛点
 * 实现：VectorRAG + GraphRAG + 检索重排序
 */
@Slf4j
@Component
@RequiredArgsConstructor
@SuppressWarnings("null") // 忽略 Protobuf 生成代码的 @Nonnull 检查警告
public class HybridRetrievalTool implements AgentTool {
    
    private final ObjectMapper objectMapper;
    private final Driver neo4jDriver;
    
    @Value("${qdrant.host:localhost}")
    private String qdrantHost;
    
    @Value("${qdrant.grpc-port:6334}")
    private int qdrantPort;
    
    @Value("${qdrant.collection.book:book_chunks}")
    private String bookCollection;
    
    @Value("${retrieval.vector.top-k:20}")
    private int vectorTopK;
    
    @Value("${retrieval.rerank.top-k:5}")
    private int rerankTopK;
    
    @Value("${retrieval.graph.max-hops:3}")
    private int maxHops;
    
    @Override
    public String getName() {
        return "hybrid_retrieval";
    }
    
    @Override
    public String getDescription() {
        return "混合检索工具，结合向量检索和图检索，用于从书籍中查找相关信息。支持防剧透过滤和多跳逻辑推理。";
    }
    
    @Override
    public JsonNode getParametersSchema() {
        ObjectNode schema = objectMapper.createObjectNode();
        schema.put("type", "object");
        
        ObjectNode properties = objectMapper.createObjectNode();
        
        ObjectNode query = objectMapper.createObjectNode();
        query.put("type", "string");
        query.put("description", "检索查询文本");
        properties.set("query", query);
        
        ObjectNode bookId = objectMapper.createObjectNode();
        bookId.put("type", "integer");
        bookId.put("description", "书籍ID");
        properties.set("book_id", bookId);
        
        ObjectNode maxResults = objectMapper.createObjectNode();
        maxResults.put("type", "integer");
        maxResults.put("description", "最大返回结果数");
        maxResults.put("default", 5);
        properties.set("max_results", maxResults);
        
        ObjectNode includeGraph = objectMapper.createObjectNode();
        includeGraph.put("type", "boolean");
        includeGraph.put("description", "是否包含图检索结果");
        includeGraph.put("default", true);
        properties.set("include_graph", includeGraph);
        
        schema.set("properties", properties);
        schema.putArray("required").add("query").add("book_id");
        
        return schema;
    }
    
    @Override
    public ToolResult execute(Map<String, Object> parameters, ToolContext context) {
        try {
            String query = (String) parameters.get("query");
            Long bookId = ((Number) parameters.get("book_id")).longValue();
            Integer maxResults = (Integer) parameters.getOrDefault("max_results", 5);
            Boolean includeGraph = (Boolean) parameters.getOrDefault("include_graph", true);
            
            log.info("执行混合检索 - query: {}, bookId: {}, userId: {}", 
                    query, bookId, context.getUserId());
            
            // 1. 向量检索（VectorRAG）
            List<VectorResult> vectorResults = performVectorRetrieval(query, bookId, context);
            
            // 2. 图检索（GraphRAG）
            List<GraphResult> graphResults = includeGraph ? 
                    performGraphRetrieval(query, bookId, context) : new ArrayList<>();
            
            // 3. 检索重排序
            List<RetrievalResult> allResults = combineAndRerank(vectorResults, graphResults);
            
            // 4. 截取Top结果
            List<RetrievalResult> topResults = allResults.stream()
                    .limit(maxResults)
                    .collect(Collectors.toList());
            
            // 5. 构建返回数据
            Map<String, Object> resultData = new HashMap<>();
            resultData.put("query", query);
            resultData.put("book_id", bookId);
            resultData.put("total_results", allResults.size());
            resultData.put("results", topResults);
            resultData.put("vector_count", vectorResults.size());
            resultData.put("graph_count", graphResults.size());
            
            // 6. 添加元数据
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("retrieval_time", System.currentTimeMillis());
            metadata.put("user_current_page", context.getCurrentPage());
            metadata.put("spoil_protection_enabled", true);
            
            return ToolResult.success(resultData, metadata);
            
        } catch (Exception e) {
            log.error("混合检索执行失败", e);
            return ToolResult.error("检索失败: " + e.getMessage());
        }
    }
    
    /**
     * 执行向量检索
     */
    private List<VectorResult> performVectorRetrieval(String query, Long bookId, ToolContext context) {
        List<VectorResult> results = new ArrayList<>();
        
        try (QdrantClient client = new QdrantClient(
                QdrantGrpcClient.newBuilder(qdrantHost, qdrantPort, false).build())) {
            
            // 生成查询向量
            List<Float> queryVector = generateMockEmbedding(query, 384);
            
            // 构建防剧透过滤器
            Points.Filter filter = buildSpoilerFilter(bookId, context.getCurrentPage());
            
            // 执行向量搜索
            Points.SearchPoints searchRequest = Points.SearchPoints.newBuilder()
                    .setCollectionName(bookCollection)
                    .addAllVector(queryVector)
                    .setFilter(filter)
                    .setLimit(vectorTopK)
                    // 修复 1: 使用 WithPayloadSelector 包装 boolean
                    .setWithPayload(Points.WithPayloadSelector.newBuilder().setEnable(true).build())
                    // 使用 WithVectorsSelector 包装布尔值
                    .setWithVectors(Points.WithVectorsSelector.newBuilder().setEnable(false).build())
                    .build();
            
            // 修复 2: searchAsync 返回的是 List<ScoredPoint>
            List<Points.ScoredPoint> responsePoints = client.searchAsync(searchRequest).get();
            
            // 处理搜索结果
            for (Points.ScoredPoint point : responsePoints) {
                VectorResult result = parseVectorResult(point);
                if (result != null) {
                    results.add(result);
                }
            }
            
            log.debug("向量检索完成 - query: {}, results: {}", query, results.size());
            
        } catch (Exception e) {
            log.error("向量检索失败 - query: {}", query, e);
        }
        
        return results;
    }
    
    /**
     * 执行图检索
     */
    private List<GraphResult> performGraphRetrieval(String query, Long bookId, ToolContext context) {
        List<GraphResult> results = new ArrayList<>();
        
        try (Session session = neo4jDriver.session()) {
            // 提取查询中的实体
            List<String> entities = extractEntities(query);
            
            if (entities.isEmpty()) {
                return results;
            }
            
            // 构建Cypher查询
            String cypherQuery = buildGraphQuery(entities, bookId, maxHops);
            
            // 执行图查询
            Result result = session.run(cypherQuery, Map.of(
                    "entities", entities,
                    "bookId", bookId,
                    "maxHops", maxHops
            ));
            
            // 处理图结果
            while (result.hasNext()) {
                org.neo4j.driver.Record record = result.next();
                GraphResult graphResult = parseGraphResult(record);
                if (graphResult != null) {
                    results.add(graphResult);
                }
            }
            
            log.debug("图检索完成 - query: {}, entities: {}, results: {}", 
                    query, entities, results.size());
            
        } catch (Exception e) {
            log.error("图检索失败 - query: {}", query, e);
        }
        
        return results;
    }
    
    /**
     * 构建防剧透过滤器
     */
    private Points.Filter buildSpoilerFilter(Long bookId, Integer currentPage) {
        Points.Filter.Builder filterBuilder = Points.Filter.newBuilder();
        
        // 修复 3: addMust 需要接收 Points.Condition，需手动包装 FieldCondition
        filterBuilder.addMust(Points.Condition.newBuilder()
                .setField(Points.FieldCondition.newBuilder()
                        .setKey("book_id")
                        .setMatch(Points.Match.newBuilder()
                                .setInteger(bookId)
                                .build())
                        .build())
                .build());
        
        // 页码必须小于等于当前阅读页码（防剧透）
        if (currentPage != null && currentPage > 0) {
            filterBuilder.addMust(Points.Condition.newBuilder()
                    .setField(Points.FieldCondition.newBuilder()
                            .setKey("page_num")
                            .setRange(Points.Range.newBuilder()
                                    .setLte(currentPage.doubleValue())
                                    .build())
                            .build())
                    .build());
        }
        
        return filterBuilder.build();
    }
    
    /**
     * 提取实体
     */
    private List<String> extractEntities(String query) {
        List<String> entities = new ArrayList<>();
        
        String[] keywords = query.split("[\\s,，。？！；：]+");
        for (String keyword : keywords) {
            if (keyword.length() > 1 && !isStopWord(keyword)) {
                entities.add(keyword);
            }
        }
        
        return entities.stream()
                .distinct()
                .limit(5)
                .collect(Collectors.toList());
    }
    
    /**
     * 构建图查询
     */
    private String buildGraphQuery(List<String> entities, Long bookId, int maxHops) {
        return """
                MATCH path = (start:Entity)-[*1..%d]-(end:Entity)
                WHERE start.name IN $entities 
                  AND end.book_id = $bookId
                  AND ALL(node IN nodes(path) WHERE node.book_id = $bookId)
                WITH path, 
                     reduce(distance = 0, rel IN relationships(path) | distance + 1) AS totalHops,
                     [node IN nodes(path) | node.name] AS entityPath
                RETURN entityPath, totalHops,
                       [rel IN relationships(path) | type(rel)] AS relationshipTypes,
                       [node IN nodes(path) | node.description] AS descriptions
                ORDER BY totalHops
                LIMIT 10
                """.formatted(maxHops);
    }
    
    /**
     * 合并和重排序
     */
    private List<RetrievalResult> combineAndRerank(List<VectorResult> vectorResults, 
                                                  List<GraphResult> graphResults) {
        List<RetrievalResult> allResults = new ArrayList<>();
        
        for (VectorResult vectorResult : vectorResults) {
            RetrievalResult result = new RetrievalResult();
            result.setType("vector");
            result.setContent(vectorResult.getText());
            result.setScore(vectorResult.getScore());
            result.setMetadata(vectorResult.getMetadata());
            allResults.add(result);
        }
        
        for (GraphResult graphResult : graphResults) {
            RetrievalResult result = new RetrievalResult();
            result.setType("graph");
            result.setContent(graphResult.getPathDescription());
            result.setScore(graphResult.getRelevanceScore());
            result.setMetadata(graphResult.getMetadata());
            allResults.add(result);
        }
        
        allResults.sort((a, b) -> Double.compare(b.getScore(), a.getScore()));
        
        return allResults;
    }
    
    /**
     * 解析向量结果
     */
    private VectorResult parseVectorResult(Points.ScoredPoint point) {
        try {
            // 修复 4: Payload 是 Map<String, JsonWithInt.Value> 类型，需手动提取基本数据类型
            Map<String, JsonWithInt.Value> payloadMap = point.getPayloadMap();
            
            VectorResult result = new VectorResult();
            result.setText(payloadMap.containsKey("text") ? payloadMap.get("text").getStringValue() : "");
            result.setScore(point.getScore());
            
            Map<String, Object> metadata = new HashMap<>();
            if (payloadMap.containsKey("page_num")) {
                metadata.put("page_num", payloadMap.get("page_num").getIntegerValue());
            }
            if (payloadMap.containsKey("chapter_id")) {
                metadata.put("chapter_id", payloadMap.get("chapter_id").getIntegerValue());
            }
            if (payloadMap.containsKey("chunk_id")) {
                metadata.put("chunk_id", payloadMap.get("chunk_id").getIntegerValue());
            }
            if (payloadMap.containsKey("entity_tags")) {
                metadata.put("entity_tags", payloadMap.get("entity_tags").toString());
            }
            
            result.setMetadata(metadata);
            
            return result;
        } catch (Exception e) {
            log.error("解析向量结果失败", e);
            return null;
        }
    }
    
    /**
     * 解析图结果
     */
    private GraphResult parseGraphResult(org.neo4j.driver.Record record) {
        try {
            GraphResult result = new GraphResult();
            
            List<String> entityPath = record.get("entityPath").asList(v -> v.asString());
            List<String> relationshipTypes = record.get("relationshipTypes").asList(v -> v.asString());
            List<String> descriptions = record.get("descriptions").asList(v -> v.asString());
            int totalHops = record.get("totalHops").asInt();
            
            StringBuilder pathDesc = new StringBuilder();
            for (int i = 0; i < entityPath.size(); i++) {
                pathDesc.append(entityPath.get(i));
                if (i < relationshipTypes.size()) {
                    pathDesc.append(" -[").append(relationshipTypes.get(i)).append("]-> ");
                }
            }
            
            result.setEntityPath(entityPath);
            result.setRelationshipTypes(relationshipTypes);
            result.setPathDescription(pathDesc.toString());
            result.setTotalHops(totalHops);
            
            double relevanceScore = 1.0 / (1.0 + totalHops);
            result.setRelevanceScore(relevanceScore);
            
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("descriptions", descriptions);
            metadata.put("total_hops", totalHops);
            
            result.setMetadata(metadata);
            
            return result;
        } catch (Exception e) {
            log.error("解析图结果失败", e);
            return null;
        }
    }
    
    /**
     * 生成模拟Embedding
     */
    private List<Float> generateMockEmbedding(String text, int dimensions) {
        List<Float> embedding = new ArrayList<>(dimensions);
        int hash = text.hashCode();
        
        for (int i = 0; i < dimensions; i++) {
            long seed = hash * 31L + i * 17L;
            float value = (float) (Math.sin(seed) * 0.5);
            embedding.add(value);
        }
        
        return embedding;
    }
    
    /**
     * 判断是否为停用词
     */
    private boolean isStopWord(String word) {
        Set<String> stopWords = Set.of(
                "的", "了", "在", "是", "我", "有", "和", "就",
                "不", "人", "都", "一", "一个", "上", "也", "很",
                "到", "说", "要", "去", "你", "会", "着", "没有",
                "看", "好", "自己", "这"
        );
        
        return stopWords.contains(word.toLowerCase());
    }
    
    /**
     * 向量检索结果
     */
    @lombok.Data
    private static class VectorResult {
        private String text;
        private double score;
        private Map<String, Object> metadata;
    }
    
    /**
     * 图检索结果
     */
    @lombok.Data
    private static class GraphResult {
        private List<String> entityPath;
        private List<String> relationshipTypes;
        private String pathDescription;
        private int totalHops;
        private double relevanceScore;
        private Map<String, Object> metadata;
    }
    
    /**
     * 检索结果
     */
    @lombok.Data
    private static class RetrievalResult {
        private String type; // vector or graph
        private String content;
        private double score;
        private Map<String, Object> metadata;
    }
}