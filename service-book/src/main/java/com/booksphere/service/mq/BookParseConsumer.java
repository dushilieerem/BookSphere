package com.booksphere.service.mq;

import com.booksphere.dto.BookParseMessage;
import com.booksphere.entity.Book;
import com.booksphere.service.BookService;
import com.booksphere.service.WebSocketProgressService;
import com.booksphere.service.impl.BookParseServiceImpl;
import com.booksphere.util.RedisLockUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 书籍解析消息消费者
 * 企业级消费者设计：限流 + 幂等性 + 死信队列兜底
 */
@Slf4j
@Service
@RocketMQMessageListener(
        topic = "book-parse-topic",
        consumerGroup = "book-parse-consumer-group",
        // 🟢 修复3：将废弃的 consumeThreadMax 替换为 consumeThreadNumber
        consumeThreadNumber = 2,
        maxReconsumeTimes = 3
)
public class BookParseConsumer implements RocketMQListener<BookParseMessage> {
    
    @Autowired
    private BookParseServiceImpl bookParseService;
    
    @Autowired
    private BookService bookService;
    
    @Autowired
    private RedisLockUtil redisLockUtil;
    
    @Autowired
    private WebSocketProgressService progressService;
    
    @Autowired
    private BookParseProducer bookParseProducer;
    
    /**
     * 消费消息 - 企业级解析流水线
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void onMessage(BookParseMessage message) {
        Long bookId = message.getBookId();
        Long userId = message.getUserId();
        String messageId = message.getMessageId();
        
        log.info("🎯 开始消费解析消息 - bookId: {}, userId: {}, messageId: {}", bookId, userId, messageId);
        
        try {
            // ========== 1. 企业级幂等性校验 ==========
            if (!checkIdempotent(bookId, messageId)) {
                log.warn("⚠️ 消息已处理或正在处理中，跳过 - bookId: {}, messageId: {}", bookId, messageId);
                return;
            }
            
            // ========== 2. 获取分布式锁 ==========
            if (!acquireParseLock(bookId, messageId)) {
                log.warn("⚠️ 获取解析锁失败，可能正在被其他消费者处理 - bookId: {}", bookId);
                return;
            }
            
            try {
                // ========== 3. 验证书籍状态 ==========
                Book book = validateBookStatus(bookId);
                if (book == null) {
                    return;
                }
                
                // ========== 4. 推送解析开始消息 ==========
                progressService.sendParseStart(bookId, userId);
                
                // ========== 5. 执行解析流水线 ==========
                executeParsePipeline(book, userId, message);
                
                // ========== 6. 触发高阶AI任务 ==========
                triggerAiAnalysis(bookId, userId);
                
                log.info("✅ 书籍解析消费完成 - bookId: {}, userId: {}", bookId, userId);
                
            } finally {
                // ========== 7. 释放分布式锁 ==========
                releaseParseLock(bookId, messageId);
            }
            
        } catch (Exception e) {
            log.error("❌ 书籍解析消费失败 - bookId: {}, error: {}", bookId, e.getMessage(), e);
            
            // 推送错误消息
            progressService.sendParseError(bookId, userId, e.getMessage());
            
            // 更新书籍状态为解析失败
            updateBookStatus(bookId, 3, "解析失败: " + e.getMessage());
            
            // 记录错误到Redis，便于排查
            redisLockUtil.setParseProgress(bookId, 0, "解析失败: " + e.getMessage(), 60);
            
            // 如果重试次数未超限，抛出异常让RocketMQ重试
            if (message.getRetryCount() < 2) {
                message.setRetryCount(message.getRetryCount() + 1);
                throw new RuntimeException("解析失败，等待重试: " + e.getMessage());
            }
        }
    }
    
    /**
     * 企业级幂等性校验（简化版：只依赖数据库状态）
     */
    private boolean checkIdempotent(Long bookId, String messageId) {
        // 检查数据库状态，避免重复处理已完成的书籍
        Book book = bookService.getById(bookId);
        if (book != null && book.getParseStatus() == 2) {
            log.info("📌 书籍已解析完成，跳过重复处理 - bookId: {}", bookId);
            return false;
        }
        return true;
    }
    
    /**
     * 获取分布式锁
     */
    private boolean acquireParseLock(Long bookId, String requestId) {
        String lockKey = "book_parse_lock:" + bookId;
        return redisLockUtil.tryLockWithRetry(lockKey, requestId, 600, 5000);
    }
    
    /**
     * 释放分布式锁
     */
    private void releaseParseLock(Long bookId, String requestId) {
        String lockKey = "book_parse_lock:" + bookId;
        redisLockUtil.unlock(lockKey, requestId);
    }
    
    /**
     * 验证书籍状态
     */
    private Book validateBookStatus(Long bookId) {
        Book book = bookService.getById(bookId);
        if (book == null) {
            log.error("❌ 书籍不存在 - bookId: {}", bookId);
            return null;
        }
        
        if (book.getFileUrl() == null || book.getFileUrl().isEmpty()) {
            log.error("❌ 书籍文件URL为空 - bookId: {}", bookId);
            updateBookStatus(bookId, 3, "文件URL为空");
            return null;
        }
        
        if (book.getParseStatus() != 1) {
            book.setParseStatus(1);
            bookService.updateById(book);
        }
        
        return book;
    }
    
    /**
     * 执行解析流水线（使用原有 parseAndSummarize 方法）
     */
    private void executeParsePipeline(Book book, Long userId, BookParseMessage message) {
        Long bookId = book.getId();
        log.info("🏭 开始执行解析流水线 - bookId: {}, title: {}", bookId, book.getTitle());

        try {
            // 🟢 修复1：parseAndSummarize 返回 void，直接调用，不再用 String summary 接收
            bookParseService.parseAndSummarize(bookId, book.getFileUrl());
            
            // 默认设置为"解析成功"（如果后续AI分析会再更新这里，直接写固定文案即可）
            updateBookStatus(bookId, 2, "解析成功");
            
            // 🟢 修复2：调用 WebSocketProgressService 真实存在的完成方法 sendParseComplete
            progressService.sendParseComplete(bookId, userId, "解析成功");
            
            // 清除进度信息
            redisLockUtil.clearParseProgress(bookId);
            
        } catch (Exception e) {
            log.error("❌ 解析流水线执行失败 - bookId: {}, error: {}", bookId, e.getMessage(), e);
            throw e;
        }
    }
    
    /**
     * 触发高阶AI任务
     */
    private void triggerAiAnalysis(Long bookId, Long userId) {
        try {
            log.info("🧠 触发高阶AI任务 - bookId: {}, userId: {}", bookId, userId);
            boolean sent = bookParseProducer.sendAiAnalysisMessage(bookId, userId);
            if (sent) {
                log.info("✅ 高阶AI任务已触发 - bookId: {}", bookId);
            } else {
                log.warn("⚠️ 高阶AI任务触发失败 - bookId: {}", bookId);
            }
        } catch (Exception e) {
            log.error("❌ 触发高阶AI任务失败 - bookId: {}, error: {}", bookId, e.getMessage());
        }
    }
    
    /**
     * 更新书籍状态
     */
    private void updateBookStatus(Long bookId, Integer status, String summary) {
        Book book = new Book();
        book.setId(bookId);
        book.setParseStatus(status);
        if (summary != null && status == 2) {
            book.setAiSummary(summary);
        }
        bookService.updateById(book);
        log.info("📝 更新书籍状态 - bookId: {}, status: {}", bookId, status);
    }
}