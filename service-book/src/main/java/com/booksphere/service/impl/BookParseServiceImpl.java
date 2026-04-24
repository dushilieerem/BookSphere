package com.booksphere.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.booksphere.entity.Book;
import com.booksphere.mapper.BookMapper;
import com.booksphere.service.BookParseService;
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

@Slf4j
@Service
public class BookParseServiceImpl implements BookParseService {

    @Autowired
    private BookMapper bookMapper;
    @Autowired
    private ChatModel chatModel;
    @Autowired
    private MinioClient minioClient;
    @Autowired
    private EmbeddingModel embeddingModel;

    @Async
    @Override
    public void parseAndSummarize(Long bookId, String fileUrl) {
        log.info("🚀 开始企业级溯源 RAG 解析流水线，书籍 ID: {}", bookId);
        try {
            updateStatus(bookId, 1, null);
            
            // 解决中文路径乱码问题
            String objectName = URLDecoder.decode(fileUrl.substring(fileUrl.lastIndexOf("/") + 1), StandardCharsets.UTF_8.name());

            List<Document> allChunkedDocs = new ArrayList<>();
            StringBuilder summaryCollector = new StringBuilder();
            
            // 语义切分配置：建议根据实际书籍内容微调 chunkSize
            TokenTextSplitter splitter = new TokenTextSplitter(800, 100, 5, 10000, true);

            // 1. 逐页读取 PDF，保留页码元数据
            try (InputStream in = minioClient.getObject(GetObjectArgs.builder().bucket("booksphere-files").object(objectName).build());
                 PDDocument doc = Loader.loadPDF(new RandomAccessReadBuffer(in))) {
                
                int totalPages = doc.getNumberOfPages();
                log.info("📄 PDF 加载成功，共 {} 页，开始逐页提取文字...", totalPages);

                PDFTextStripper stripper = new PDFTextStripper();
                
                for (int i = 1; i <= totalPages; i++) {
                    stripper.setStartPage(i);
                    stripper.setEndPage(i);
                    String pageText = stripper.getText(doc);

                    if (pageText == null || pageText.trim().isEmpty()) continue;

                    // 收集前 4000 字左右用于生成摘要 (跳过封面页以获得更准确的摘要)
                    if (i > 1 && summaryCollector.length() < 4000) {
                        summaryCollector.append(pageText);
                    }

                    // 创建 Document 并注入 page_number 元数据，这是后期溯源的核心
                    Document pageDoc = new Document(pageText, Map.of(
                        "bookId", bookId,
                        "page_number", i,
                        "fileName", objectName
                    ));

                    // 执行切片，splitter 会自动把页码信息复制到每个小切片上
                    List<Document> pageChunks = splitter.apply(List.of(pageDoc));
                    allChunkedDocs.addAll(pageChunks);
                }
            }

            if (allChunkedDocs.isEmpty()) throw new RuntimeException("PDF 内容提取为空");

            // 2. 生成导读摘要 (🌟 增加容错：即使摘要失败也不中断解析)
            log.info("🤖 正在生成 AI 导读摘要...");
            String summary = "暂无摘要（生成时网络超时）";
            try {
                String summaryText = summaryCollector.length() > 3000 ? 
                                    summaryCollector.substring(0, 3000) : summaryCollector.toString();
                
                DashScopeChatOptions chatOptions = DashScopeChatOptions.builder().withModel("qwen-turbo").build();
                String summaryPrompt = "你是一个专业的图书导读员。请根据以下书籍正文片段，生成一段100字以内的摘要，重点介绍核心思想：\n" + summaryText;
                
                // 🟢 修复：使用 getText() 替代 getContent() 获取 AI 的输出
                summary = chatModel.call(new Prompt(summaryPrompt, chatOptions)).getResult().getOutput().getText();
                log.info("✅ 摘要生成成功");
            } catch (Exception e) {
                log.warn("⚠️ 摘要生成异常: {}，将跳过摘要并继续处理向量入库", e.getMessage());
            }

            // 3. 向量化处理 (🌟 核心修正：Batch Size 必须 <= 10)
            log.info("🧠 开始分批向量化 {} 个切片...", allChunkedDocs.size());
            
            // 🟢 修复：不直接存 Document，而是存 Qdrant 需要的数据 Map
            List<Map<String, Object>> qdrantPoints = new ArrayList<>();
            DashScopeEmbeddingOptions embedOptions = DashScopeEmbeddingOptions.builder().withModel("text-embedding-v3").build();
            
            // 阿里接口限制 batch 不得大于 10
            int batchSize = 10;

            for (int i = 0; i < allChunkedDocs.size(); i += batchSize) {
                int end = Math.min(i + batchSize, allChunkedDocs.size());
                List<Document> batch = allChunkedDocs.subList(i, end);
                
                // 🟢 修复：使用 getText() 替代 getContent()
                List<String> texts = batch.stream().map(Document::getText).collect(Collectors.toList());

                try {
                    log.info("正在向量化第 {} - {} 条切片...", i, end);
                    EmbeddingResponse response = embeddingModel.call(new EmbeddingRequest(texts, embedOptions));
                    
                    for (int j = 0; j < batch.size(); j++) {
                        Document d = batch.get(j);
                        float[] vector = response.getResults().get(j).getOutput();
                        
                        // 🟢 修复：直接构造 Qdrant 的点位数据，绕开 Document 没法存 vector 的问题
                        Map<String, Object> point = new HashMap<>();
                        point.put("id", UUID.randomUUID().toString());
                        point.put("vector", vector);
                        
                        Map<String, Object> payload = new HashMap<>(d.getMetadata());
                        payload.put("content", d.getText()); // 🟢 修复：使用 getText()
                        point.put("payload", payload);
                        
                        qdrantPoints.add(point);
                    }
                    
                    // 防限流：小幅休眠
                    Thread.sleep(150);
                } catch (Exception e) {
                    log.error("❌ 向量化批次发生错误: {}", e.getMessage());
                    throw e; // 如果无法生成向量，后续检索将失效，建议直接抛出
                }
            }

            // 4. 将处理好的向量及页码元数据写入 Qdrant
            log.info("💾 正在将 {} 个向量点位写入 Qdrant...", qdrantPoints.size());
            // 🟢 修复：传入组装好的点位列表
            saveToQdrantDirectly(qdrantPoints);
            
            log.info("✅ 书籍 ID: {} 解析流程圆满完成！", bookId);
            updateStatus(bookId, 2, summary);

        } catch (Exception e) {
            log.error("❌ 解析流水线崩溃: {}", e.getMessage(), e);
            updateStatus(bookId, 3, null);
        }
    }

    /**
     * 直接通过 RestTemplate 调用 Qdrant 批量写入接口
     * 🟢 修复：直接接收拼装好的点位 Map 集合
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

        // 使用 PUT 请求写入点位
        restTemplate.exchange(url, org.springframework.http.HttpMethod.PUT, entity, String.class);
    }

    private void updateStatus(Long bookId, Integer status, String summary) {
        LambdaUpdateWrapper<Book> uw = new LambdaUpdateWrapper<>();
        uw.eq(Book::getId, bookId).set(Book::getParseStatus, status);
        if (summary != null) uw.set(Book::getAiSummary, summary);
        bookMapper.update(null, uw);
    }
}