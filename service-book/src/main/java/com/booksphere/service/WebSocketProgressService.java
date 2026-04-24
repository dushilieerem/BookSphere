package com.booksphere.service;

import com.booksphere.config.BookProgressWebSocketHandler;
import com.booksphere.dto.ProgressMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * WebSocket进度推送服务
 * 在解析流水线的各个节点推送进度
 */
@Slf4j
@Service
public class WebSocketProgressService {
    
    @Autowired
    private BookProgressWebSocketHandler webSocketHandler;
    
    /**
     * 推送解析开始消息
     */
    public void sendParseStart(Long bookId, Long userId) {
        ProgressMessage message = ProgressMessage.progress(bookId, 5, "开始解析PDF文件...");
        webSocketHandler.sendMessageToUser(userId, message);
        log.info("📤 推送解析开始消息 - bookId: {}, userId: {}", bookId, userId);
    }
    
    /**
     * 推送文件下载进度
     */
    public void sendFileDownloadProgress(Long bookId, Long userId, int progress) {
        ProgressMessage message = ProgressMessage.progress(bookId, progress, "正在下载文件...");
        webSocketHandler.sendMessageToUser(userId, message);
    }
    
    /**
     * 推送PDF解析进度
     */
    public void sendPdfParseProgress(Long bookId, Long userId, int currentPage, int totalPages) {
        int progress = 10 + (int) ((currentPage * 30.0) / totalPages); // 10-40%
        String message = String.format("正在解析PDF (%d/%d页)...", currentPage, totalPages);
        ProgressMessage progressMessage = ProgressMessage.progress(bookId, progress, message);
        webSocketHandler.sendMessageToUser(userId, progressMessage);
    }
    
    /**
     * 推送文本切片进度
     */
    public void sendTextSplitProgress(Long bookId, Long userId, int currentChunk, int totalChunks) {
        int progress = 40 + (int) ((currentChunk * 20.0) / totalChunks); // 40-60%
        String message = String.format("正在切分文本 (%d/%d片段)...", currentChunk, totalChunks);
        ProgressMessage progressMessage = ProgressMessage.progress(bookId, progress, message);
        webSocketHandler.sendMessageToUser(userId, progressMessage);
    }
    
    /**
     * 推送向量化进度
     */
    public void sendEmbeddingProgress(Long bookId, Long userId, int currentBatch, int totalBatches) {
        int progress = 60 + (int) ((currentBatch * 30.0) / totalBatches); // 60-90%
        String message = String.format("正在生成AI向量 (%d/%d批次)...", currentBatch, totalBatches);
        ProgressMessage progressMessage = ProgressMessage.progress(bookId, progress, message);
        webSocketHandler.sendMessageToUser(userId, progressMessage);
    }
    
    /**
     * 推送向量存储进度
     */
    public void sendVectorStoreProgress(Long bookId, Long userId, int progress) {
        int finalProgress = 90 + progress / 10; // 90-100%
        String message = "正在存储向量到知识库...";
        ProgressMessage progressMessage = ProgressMessage.progress(bookId, finalProgress, message);
        webSocketHandler.sendMessageToUser(userId, progressMessage);
    }
    
    /**
     * 推送AI摘要生成进度
     */
    public void sendSummaryProgress(Long bookId, Long userId) {
        ProgressMessage message = ProgressMessage.progress(bookId, 95, "正在生成AI导读摘要...");
        webSocketHandler.sendMessageToUser(userId, message);
    }
    
    /**
     * 推送解析完成消息
     */
    public void sendParseComplete(Long bookId, Long userId, String summary) {
        String message = "解析完成！" + (summary != null ? " AI摘要已生成。" : "");
        ProgressMessage progressMessage = ProgressMessage.complete(bookId, message);
        webSocketHandler.sendMessageToUser(userId, progressMessage);
        log.info("✅ 推送解析完成消息 - bookId: {}, userId: {}", bookId, userId);
    }
    
    /**
     * 推送解析失败消息
     */
    public void sendParseError(Long bookId, Long userId, String error) {
        ProgressMessage message = ProgressMessage.error(bookId, error);
        webSocketHandler.sendMessageToUser(userId, message);
        log.error("❌ 推送解析失败消息 - bookId: {}, userId: {}, error: {}", bookId, userId, error);
    }
    
    /**
     * 推送高阶AI任务开始
     */
    public void sendAiAnalysisStart(Long bookId, Long userId, String taskType) {
        String message = String.format("开始%s分析...", taskType);
        ProgressMessage progressMessage = ProgressMessage.progress(bookId, 0, message);
        webSocketHandler.sendMessageToUser(userId, progressMessage);
        log.info("🧠 推送AI分析开始消息 - bookId: {}, userId: {}, task: {}", bookId, userId, taskType);
    }
    
    /**
     * 推送高阶AI任务进度
     */
    public void sendAiAnalysisProgress(Long bookId, Long userId, String taskType, int progress) {
        String message = String.format("正在%s分析...", taskType);
        ProgressMessage progressMessage = ProgressMessage.progress(bookId, progress, message);
        webSocketHandler.sendMessageToUser(userId, progressMessage);
    }
    
    /**
     * 推送高阶AI任务完成
     */
    public void sendAiAnalysisComplete(Long bookId, Long userId, String taskType, String result) {
        String message = String.format("%s分析完成！", taskType);
        ProgressMessage progressMessage = ProgressMessage.complete(bookId, message);
        webSocketHandler.sendMessageToUser(userId, progressMessage);
        log.info("✅ 推送AI分析完成消息 - bookId: {}, userId: {}, task: {}", bookId, userId, taskType);
    }
    
    /**
     * 检查用户是否在线
     */
    public boolean isUserOnline(Long userId) {
        // 这里简化处理，实际应该检查WebSocket连接
        return true; // 假设用户在线，由前端处理离线情况
    }
}