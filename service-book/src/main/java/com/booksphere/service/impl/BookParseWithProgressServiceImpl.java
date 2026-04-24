package com.booksphere.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.booksphere.entity.Book;
import com.booksphere.mapper.BookMapper;
import com.booksphere.service.BookParseService;
import com.booksphere.service.WebSocketProgressService;
import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatOptions;
import com.alibaba.cloud.ai.dashscope.embedding.DashScopeEmbeddingOptions;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.io.InputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 支持进度推送的书籍解析服务
 * 企业级解析流水线 + WebSocket实时进度
 */
@Slf4j
@Service
public class BookParseWithProgressServiceImpl implements BookParseService {
    
    @Autowired
    private BookMapper bookMapper;
    
    @Autowired
    private ChatModel chatModel;
    
    @Autowired
    private MinioClient minioClient;
    
    @Autowired
    private EmbeddingModel embeddingModel;
    
    @Autowired
    private WebSocketProgressService progressService;
    
    /**
     * 原有的异步解析方法（兼容旧代码）
     */
    @Async
    @Override
    public void parseAndSummarize(Long bookId, String fileUrl) {
        // 调用新的带进度的方法，userId设为null（旧代码不推送进度）
        parseAndSummarizeWithProgress(bookId, fileUrl, null);
    }
    
    /**
     * 新的带进度推送的解析方法
     * @param bookId 书籍ID
     * @param fileUrl 文件URL
     * @param userId 用户ID（用于进度推送，可为null）
     */
    @Async
    public void parseAndSummarizeWithProgress(Long bookId, String fileUrl, Long userId) {
        log.info("🚀 开始企业级溯源RAG解析流水线（带进度推送），书籍ID: {}, userId: {}", bookId, userId);
        
        try {
            // 更新状态为解析中
            updateStatus(bookId, 1, null);
            
            // 推送解析开始消息
            if (userId != null) {
                progressService.sendParseStart(bookId, userId);
            }
            
            // 解决中文路径乱码问题
            String objectName = URLDecoder.decode(fileUrl.substring(fileUrl.lastIndexOf("/") + 1), StandardCharsets.UTF_8.name());
            
            List<Document> allChunkedDocs = new ArrayList<>();
            StringBuilder summaryCollector = new StringBuilder();
            
            // 语义切分配置
            TokenTextSplitter splitter = new TokenTextSplitter(800, 100, 5, 10000, true);
            
            // ========== 阶段1：PDF解析 ==========
            if (userId != null) {
                progressService.sendFileDownloadProgress(bookId, userId, 10);
            }
            
            try (InputStream in = minioClient.getObject(GetObjectArgs.builder().bucket("booksphere-files").object(objectName).build());
                 PDDocument doc = Loader.loadPDF(new RandomAccessReadBuffer(in))) {
                
                int totalPages = doc.getNumberOfPages();
                log.info("📄 PDF加载成功，共{}页，开始逐页提取文字...", totalPages);
                
                PDFTextStripper stripper = new PDFTextStripper();
                
                for (int i = 1; i <= totalPages; i++) {
                    stripper.setStartPage(i);
                    stripper.setEndPage(i);
                    String pageText = stripper.getText(doc);
                    
                    if (pageText == null || pageText.trim().isEmpty()) continue;
                    
                    // 收集前4000字左右用于生成摘要
                    if (i > 1 && summaryCollector.length() < 4000) {
                        summaryCollector.append(pageText);
                    }
                    
                    // 创建Document并注入页码元数据
                    Document pageDoc = new Document(pageText, Map.of(
                            "bookId", bookId,
                            "page_number", i,
                            "fileName", objectName
                    ));
                    
                    // 执行切片
                    List<Document> pageChunks = splitter.apply(List.of(pageDoc));
                    allChunkedDocs.addAll(pageChunks);
                    
                    // 推送PDF解析进度
                    if (userId != null && i % 10 == 0) { // 每10页推送一次进度
                        progressService.sendPdfParseProgress(bookId, userId, i, totalPages);
                    }
                }
                
                // 推送PDF解析完成
                if (userId != null) {
                    progressService.sendPdfParseProgress(bookId, userId, totalPages, totalPages);
                }
            }
            
            if (allChunkedDocs.isEmpty()) {
                throw new RuntimeException("PDF内容提取为空");
            }
            
            // ========== 阶段2：文本切片 ==========
            if (userId != null) {
                progressService.sendTextSplitProgress(bookId, userId, 1, 1);
            }
            
            // ========== 阶段3：向量化处理 ==========
            log.info("🧠 开始分批向量化{}个切片...", allChunkedDocs.size());
            // 🟢 修复: 不再使用 List<Document> 存向量，而是直接构建 Qdrant 需要的点位 Map 列表
            List<Map<String, Object>> qdrantPoints = new ArrayList<>();
            DashScopeEmbeddingOptions embedOptions = DashScopeEmbeddingOptions.builder().withModel("text-embedding-v3").build();
            
            // 阿里接口限制batch不得大于10
            int batchSize = 10;
            int totalBatches = (int) Math.ceil((double) allChunkedDocs.size() / batchSize);
            
            for (int i = 0; i < allChunkedDocs.size(); i += batchSize) {
                int end = Math.min(i + batchSize, allChunkedDocs.size());
                List<Document> batch = allChunkedDocs.subList(i, end);
                
                // 🟢 修复: 适用最新的 API getText() 替代 getContent()
                List<String> texts = batch.stream().map(Document::getText).collect(Collectors.toList());
                
                int currentBatch = i / batchSize + 1;
                
                try {
                    log.info("正在向量化第{}批次 ({}-{})...", currentBatch, i, end);
                    
                    // 推送向量化进度
                    if (userId != null) {
                        progressService.sendEmbeddingProgress(bookId, userId, currentBatch, totalBatches);
                    }
                    
                    EmbeddingResponse response = embeddingModel.call(new EmbeddingRequest(texts, embedOptions));
                    
                    for (int j = 0; j < batch.size(); j++) {
                        Document d = batch.get(j);
                        float[] vector = response.getResults().get(j).getOutput();
                        
                        // 🟢 修复: 直接构建即将发送给 Qdrant 的数据结构，完美避开 Document 没有 setEmbedding 的问题
                        Map<String, Object> point = new HashMap<>();
                        point.put("id", UUID.randomUUID().toString());
                        point.put("vector", vector);
                        
                        Map<String, Object> payload = new HashMap<>(d.getMetadata());
                        payload.put("content", d.getText()); // 🟢 修复: 使用 getText()
                        point.put("payload", payload);
                        
                        qdrantPoints.add(point);
                    }
                    
                    // 防限流：小幅休眠
                    Thread.sleep(150);
                    
                } catch (Exception e) {
                    log.error("❌ 向量化批次发生错误: {}", e.getMessage());
                    throw e;
                }
            }
            
            // ========== 阶段4：向量存储 ==========
            if (userId != null) {
                progressService.sendVectorStoreProgress(bookId, userId, 0);
            }
            
            log.info("💾 正在将{}个向量点位写入Qdrant...", qdrantPoints.size());
            saveToQdrantDirectly(qdrantPoints);
            
            if (userId != null) {
                progressService.sendVectorStoreProgress(bookId, userId, 100);
            }
            
            // ========== 阶段5：生成AI摘要 ==========
            if (userId != null) {
                progressService.sendSummaryProgress(bookId, userId);
            }
            
            log.info("🤖 正在生成AI导读摘要...");
            String summary = "暂无摘要（生成时网络超时）";
            try {
                String summaryText = summaryCollector.length() > 3000 ?
                        summaryCollector.substring(0, 3000) : summaryCollector.toString();
                
                DashScopeChatOptions chatOptions = DashScopeChatOptions.builder().withModel("qwen-turbo").build();
                String summaryPrompt = "你是一个专业的图书导读员。请根据以下书籍正文片段，生成一段100字以内的摘要，重点介绍核心思想：\n" + summaryText;
                
                // 🟢 修复: 使用 getText() 获取AI返回的文本，替代原有的 getContent()
                summary = chatModel.call(new Prompt(summaryPrompt, chatOptions)).getResult().getOutput().getText();
                log.info("✅ 摘要生成成功");
            } catch (Exception e) {
                log.warn("⚠️ 摘要生成异常: {}，将跳过摘要并继续处理向量入库", e.getMessage());
            }
            
            // ========== 阶段6：更新状态 ==========
            log.info("✅ 书籍ID: {} 解析流程圆满完成！", bookId);
            updateStatus(bookId, 2, summary);
            
            // 推送解析完成消息
            if (userId != null) {
                progressService.sendParseComplete(bookId, userId, summary);
            }
            
        } catch (Exception e) {
            log.error("❌ 解析流水线崩溃: {}", e.getMessage(), e);
            updateStatus(bookId, 3, null);
            
            // 推送解析失败消息
            if (userId != null) {
                progressService.sendParseError(bookId, userId, e.getMessage());
            }
        }
    }
    
    /**
     * 直接通过RestTemplate调用Qdrant批量写入接口
     * 🟢 修复: 修改入参直接接收拼装好的点位集合
     */
    private void saveToQdrantDirectly(List<Map<String, Object>> qdrantPoints) {
        RestTemplate restTemplate = new RestTemplate();
        String url = "http://localhost:6333/collections/booksphere_docs/points?wait=true";
        
        List<String> ids = new ArrayList<>();
        List<Object> vectors = new ArrayList<>();
        List<Map<String, Object>> payloads = new ArrayList<>();
        
        for (Map<String, Object> point : qdrantPoints) {
            ids.add((String) point.get("id"));
            vectors.add(point.get("vector"));
            
            @SuppressWarnings("unchecked")
            Map<String, Object> payload = (Map<String, Object>) point.get("payload");
            payloads.add(payload);
        }
        
        Map<String, Object> batch = new HashMap<>();
        batch.put("ids", ids);
        batch.put("vectors", vectors);
        batch.put("payloads", payloads);
        
        Map<String, Object> body = new HashMap<>();
        body.put("batch", batch);
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);
        
        // 使用PUT请求写入点位
        restTemplate.exchange(url, org.springframework.http.HttpMethod.PUT, entity, String.class);
    }
    
    private void updateStatus(Long bookId, Integer status, String summary) {
        LambdaUpdateWrapper<Book> uw = new LambdaUpdateWrapper<>();
        uw.eq(Book::getId, bookId).set(Book::getParseStatus, status);
        if (summary != null) uw.set(Book::getAiSummary, summary);
        bookMapper.update(null, uw);
    }
}