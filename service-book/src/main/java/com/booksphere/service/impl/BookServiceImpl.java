package com.booksphere.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.booksphere.entity.Book;
import com.booksphere.entity.ChatHistory;
import com.booksphere.mapper.BookMapper;
import com.booksphere.mapper.ChatHistoryMapper;
import com.booksphere.service.BookService;
import io.minio.MinioClient;
import io.minio.RemoveObjectArgs;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;
import reactor.core.publisher.Flux;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class BookServiceImpl extends ServiceImpl<BookMapper, Book> implements BookService {

    @Autowired
    private ChatModel chatModel;

    @Autowired
    private EmbeddingModel embeddingModel;

    @Autowired
    private ChatHistoryMapper chatHistoryMapper;

    @Autowired
    private MinioClient minioClient;

    @Value("${spring.ai.dashscope.api-key}")
    private String apiKey;

    /**
     * 🌟 内部数据传输对象：承载内容与页码
     */
    @Data
    @AllArgsConstructor
    static class SearchResult {
        private String content;
        private Integer pageNumber;
    }

    @Override
    public Flux<String> chatWithBookStream(Long bookId, String question) {
        log.info("🌊 [溯源+Rerank版] 流式对话开始 - 书籍ID: {}, 问题: {}", bookId, question);
        try {
            // 1. 加载历史 (最近6条)
            List<ChatHistory> historyList = chatHistoryMapper.selectList(
                    new LambdaQueryWrapper<ChatHistory>()
                            .eq(ChatHistory::getBookId, bookId)
                            .orderByDesc(ChatHistory::getCreateTime)
                            .last("limit 6")
            );
            Collections.reverse(historyList);

            String historyContext = historyList.stream()
                    .map(h -> (h.getRole().equals("user") ? "用户: " : "助手: ") + h.getContent())
                    .collect(Collectors.joining("\n"));

            // 🌟 2. 两阶段检索 (Two-Stage Retrieval)
            float[] vector = embeddingModel.embed(question);
            
            // 👉 第一阶段：粗搜 (Recall)。从 Qdrant 搜出 15 条候选
            List<SearchResult> recallResults = searchRelatedChunksWithMetadata(bookId, vector, 15); 
            
            // 👉 第二阶段：精排 (Rerank)。让阿里模型打分，挑选最精准的 3 条
            List<SearchResult> finalResults = rerankResults(question, recallResults, 3);
            
            // 3. 构造增强知识背景
            String knowledge;
            if (finalResults.isEmpty()) {
                knowledge = "（未找到相关参考资料）";
            } else {
                StringBuilder sb = new StringBuilder();
                for (SearchResult res : finalResults) {
                    sb.append(String.format("【来源页码: %d】: %s\n\n", res.getPageNumber(), res.getContent()));
                }
                knowledge = sb.toString();
            }

            // 4. 🌟 企业级溯源 Prompt 指令
            String fullPrompt = "你是一个专业的图书助手。请严格基于提供的【参考资料】来回答【当前问题】。\n\n" +
                    "### 强制规则 ###\n" +
                    "1. 你的回答必须在引用内容后标注来源页码，格式为 [P.页码]，例如：根据作者观点，人工智能是未来的趋势 [P.12]。\n" +
                    "2. 如果一段话引用了多个页面，标注为 [P.12, P.15]。\n" +
                    "3. 如果【参考资料】中没有相关信息，请直接回答“抱歉，在本书中未找到相关内容”，不要编造任何页码和内容。\n\n" +
                    "【对话背景】:\n" + historyContext + "\n\n" +
                    "【参考资料】:\n" + knowledge + "\n\n" +
                    "【当前问题】:\n" + question;

            saveHistory(bookId, "user", question);

            // 5. 开启流式调用
            StringBuilder fullAnswer = new StringBuilder();
            
            return chatModel.stream(fullPrompt)
                    .map(obj -> {
                        String chunk = String.valueOf(obj);
                        if (chunk != null && !"null".equals(chunk)) {
                            fullAnswer.append(chunk);
                            return chunk;
                        }
                        return "";
                    })
                    .doOnComplete(() -> {
                        log.info("✅ 溯源对话流完成，保存 AI 回答");
                        saveHistory(bookId, "assistant", fullAnswer.toString());
                    });

        } catch (Exception e) {
            log.error("❌ 溯源对话异常: {}", e.getMessage());
            return Flux.just("溯源引擎暂时不可用，请稍后再试。");
        }
    }

    /**
     * 🌟 企业级精排模块 (Rerank)
     */
    @SuppressWarnings("unchecked")
    private List<SearchResult> rerankResults(String question, List<SearchResult> candidates, int topN) {
        if (candidates == null || candidates.isEmpty()) return Collections.emptyList();
        if (candidates.size() <= topN) return candidates;

        log.info("⚖️ 开始 Rerank 精排，候选片段数: {}", candidates.size());
        RestTemplate restTemplate = new RestTemplate();
        String url = "https://dashscope.aliyuncs.com/api/v1/services/rerank/text-rerank/text-rerank";

        try {
            Map<String, Object> body = new HashMap<>();
            body.put("model", "gte-rerank"); 
            
            Map<String, Object> input = new HashMap<>();
            input.put("query", question);
            List<String> docsText = candidates.stream().map(SearchResult::getContent).collect(Collectors.toList());
            input.put("documents", docsText);
            body.put("input", input);

            Map<String, Object> parameters = new HashMap<>();
            parameters.put("return_documents", false);
            parameters.put("top_n", topN);
            body.put("parameters", parameters);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("Authorization", "Bearer " + apiKey);
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);

            Map<String, Object> response = restTemplate.postForObject(url, entity, Map.class);

            if (response != null && response.containsKey("output")) {
                Map<String, Object> output = (Map<String, Object>) response.get("output");
                List<Map<String, Object>> results = (List<Map<String, Object>>) output.get("results");

                List<SearchResult> finalResults = new ArrayList<>();
                for (Map<String, Object> res : results) {
                    Number index = (Number) res.get("index");
                    finalResults.add(candidates.get(index.intValue()));
                }
                return finalResults;
            }
        } catch (Exception e) {
            // 🌟 修复：异常时应返回原始列表的前 N 项，而不是 Flux
            log.error("⚠️ Rerank 异常，降级使用向量检索排序: {}", e.getMessage());
        }

        // 兜底返回原检索结果的前 N 条
        return candidates.subList(0, Math.min(topN, candidates.size()));
    }

    @Override
    public String chatWithBook(Long bookId, String question) {
        try {
            return chatWithBookStream(bookId, question)
                    .collectList()
                    .block()
                    .stream()
                    .collect(Collectors.joining());
        } catch (Exception e) {
            return "对话失败";
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removeBookComplete(Long id) {
        Book book = this.getById(id);
        if (book == null) return false;

        log.info("🗑️ 开始全链路删除书籍: {} (ID: {})", book.getTitle(), id);
        try {
            deleteVectorsFromQdrant(id);

            String rawFileName = book.getFileUrl().substring(book.getFileUrl().lastIndexOf("/") + 1);
            String objectName = URLDecoder.decode(rawFileName, StandardCharsets.UTF_8.name());

            minioClient.removeObject(
                RemoveObjectArgs.builder()
                    .bucket("booksphere-files")
                    .object(objectName)
                    .build()
            );
            
            chatHistoryMapper.delete(new LambdaQueryWrapper<ChatHistory>().eq(ChatHistory::getBookId, id));
            this.removeById(id);

            log.info("✅ 书籍已彻底从系统移除");
            return true;
        } catch (Exception e) {
            log.error("❌ 删除书籍失败: {}", e.getMessage());
            throw new RuntimeException("删除失败，已回滚记录");
        }
    }

    private void deleteVectorsFromQdrant(Long bookId) {
        RestTemplate restTemplate = new RestTemplate();
        String url = "http://localhost:6333/collections/booksphere_docs/points/delete";

        Map<String, Object> filter = Map.of(
            "filter", Map.of(
                "must", List.of(Map.of("key", "bookId", "match", Map.of("value", bookId)))
            )
        );

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(filter, headers);
        restTemplate.postForObject(url, entity, String.class);
    }

    @SuppressWarnings("unchecked") 
    private List<SearchResult> searchRelatedChunksWithMetadata(Long bookId, float[] vector, int limit) {
        RestTemplate restTemplate = new RestTemplate();
        String url = "http://localhost:6333/collections/booksphere_docs/points/search";

        Map<String, Object> query = new HashMap<>();
        query.put("vector", vector);
        // 🌟 修复：应用传入的 limit 参数
        query.put("limit", limit); 
        query.put("with_payload", true);
        query.put("filter", Map.of(
            "must", List.of(Map.of("key", "bookId", "match", Map.of("value", bookId)))
        ));

        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(query, headers);
            
            Map<String, Object> response = restTemplate.postForObject(url, entity, Map.class);
            if (response == null || !response.containsKey("result")) return Collections.emptyList();

            List<Map<String, Object>> resultList = (List<Map<String, Object>>) response.get("result");
            
            return resultList.stream()
                    .map(res -> {
                        Map<String, Object> payload = (Map<String, Object>) res.get("payload");
                        if (payload == null) return null;
                        
                        String content = (String) payload.get("content");
                        Object pageObj = payload.get("page_number");
                        Integer pageNum = (pageObj instanceof Number) ? ((Number) pageObj).intValue() : 0;
                        
                        return new SearchResult(content, pageNum);
                    })
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("❌ Qdrant 检索异常: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private void saveHistory(Long bookId, String role, String content) {
        if (content == null || content.trim().isEmpty()) return;
        ChatHistory history = new ChatHistory();
        history.setBookId(bookId);
        history.setRole(role);
        history.setContent(content);
        chatHistoryMapper.insert(history);
    }
}