package com.booksphere.service.mq;

import com.booksphere.dto.BookParseMessage;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;

/**
 * 书籍解析消息生产者
 * 负责将解析任务投递到RocketMQ
 */
@Slf4j
@Service
public class BookParseProducer {
    
    /**
     * 书籍解析主题
     */
    private static final String BOOK_PARSE_TOPIC = "book-parse-topic";
    
    /**
     * AI分析主题（用于高阶AI任务）
     */
    private static final String BOOK_AI_ANALYSIS_TOPIC = "book-ai-analysis-topic";
    
    @Autowired
    private RocketMQTemplate rocketMQTemplate;
    
    /**
     * 发送书籍解析消息
     * @param message 解析消息
     * @return 是否发送成功
     */
    public boolean sendParseMessage(BookParseMessage message) {
        try {
            log.info("🚀 发送书籍解析消息到RocketMQ - bookId: {}, userId: {}", 
                    message.getBookId(), message.getUserId());
            
            // 构建消息
            Message<BookParseMessage> mqMessage = MessageBuilder
                    .withPayload(message)
                    .setHeader("KEYS", message.getMessageId())
                    .build();
            
            // 发送同步消息，确保消息投递成功
            rocketMQTemplate.syncSend(BOOK_PARSE_TOPIC, mqMessage);
            
            log.info("✅ 书籍解析消息发送成功 - messageId: {}", message.getMessageId());
            return true;
            
        } catch (Exception e) {
            log.error("❌ 发送书籍解析消息失败 - bookId: {}, error: {}", 
                    message.getBookId(), e.getMessage(), e);
            return false;
        }
    }
    
    /**
     * 发送AI分析消息（用于高阶AI任务）
     * @param bookId 书籍ID
     * @param userId 用户ID
     * @return 是否发送成功
     */
    public boolean sendAiAnalysisMessage(Long bookId, Long userId) {
        try {
            log.info("🧠 发送AI分析消息到RocketMQ - bookId: {}, userId: {}", bookId, userId);
            
            BookParseMessage message = new BookParseMessage(bookId, null, userId);
            message.setMessageId("ai_analysis_" + bookId + "_" + System.currentTimeMillis());
            
            Message<BookParseMessage> mqMessage = MessageBuilder
                    .withPayload(message)
                    .setHeader("KEYS", message.getMessageId())
                    .build();
            
            rocketMQTemplate.syncSend(BOOK_AI_ANALYSIS_TOPIC, mqMessage);
            
            log.info("✅ AI分析消息发送成功 - bookId: {}", bookId);
            return true;
            
        } catch (Exception e) {
            log.error("❌ 发送AI分析消息失败 - bookId: {}, error: {}", bookId, e.getMessage(), e);
            return false;
        }
    }
    
    /**
     * 发送延迟消息（用于重试）
     * @param message 消息
     * @param delayLevel 延迟级别（1-18，对应1s,5s,10s,30s,1m,2m,3m,4m,5m,6m,7m,8m,9m,10m,20m,30m,1h,2h）
     * @return 是否发送成功
     */
    public boolean sendDelayMessage(BookParseMessage message, int delayLevel) {
        try {
            log.info("⏰ 发送延迟消息 - bookId: {}, delayLevel: {}", message.getBookId(), delayLevel);
            
            Message<BookParseMessage> mqMessage = MessageBuilder
                    .withPayload(message)
                    .setHeader("KEYS", message.getMessageId())
                    .build();
            
            rocketMQTemplate.syncSend(BOOK_PARSE_TOPIC, mqMessage, 3000, delayLevel);
            
            log.info("✅ 延迟消息发送成功 - messageId: {}", message.getMessageId());
            return true;
            
        } catch (Exception e) {
            log.error("❌ 发送延迟消息失败 - bookId: {}, error: {}", 
                    message.getBookId(), e.getMessage(), e);
            return false;
        }
    }
}