package com.booksphere.search.service.mq;

import com.booksphere.search.dto.CanalMessage;
import com.booksphere.search.service.ElasticsearchSyncService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Service;

/**
 * ES同步消费者 - 处理Canal Binlog消息
 * 配置顺序消费，保证同一个ID的数据变更按序处理
 */
@Slf4j
@Service
@RequiredArgsConstructor
@RocketMQMessageListener(
        topic = "es_sync_topic",
        consumerGroup = "es-sync-consumer-group",
        consumeThreadMax = 4,  // 限制并发数，防止ES压力过大
        consumeMode = org.apache.rocketmq.spring.annotation.ConsumeMode.ORDERLY,  // 顺序消费
        messageModel = org.apache.rocketmq.spring.annotation.MessageModel.CLUSTERING
)
public class EsSyncConsumer implements RocketMQListener<String> {
    
    private final ElasticsearchSyncService elasticsearchSyncService;
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    @Override
    public void onMessage(String message) {
        try {
            log.debug("收到ES同步消息: {}", message);
            
            // 解析Canal消息
            CanalMessage canalMessage = objectMapper.readValue(message, CanalMessage.class);
            
            // 根据表名和操作类型处理消息
            if (canalMessage.isBookTable()) {
                handleBookMessage(canalMessage);
            } else if (canalMessage.isPostTable()) {
                handlePostMessage(canalMessage);
            } else {
                log.warn("收到未知表的变更消息: {}.{}", canalMessage.getDatabase(), canalMessage.getTable());
            }
            
        } catch (Exception e) {
            log.error("处理ES同步消息失败: {}", message, e);
            // RocketMQ会自动重试（配置了maxReconsumeTimes）
            throw new RuntimeException("处理消息失败", e);
        }
    }
    
    /**
     * 处理书籍表变更
     */
    private void handleBookMessage(CanalMessage canalMessage) {
        try {
            if (canalMessage.isInsert() || canalMessage.isUpdate()) {
                // 新增或更新
                Object bookId = canalMessage.getPrimaryKeyValue();
                if (bookId != null) {
                    log.info("同步书籍数据到ES: bookId={}, operation={}", bookId, canalMessage.getType());
                    elasticsearchSyncService.syncBookToEs(Long.parseLong(bookId.toString()));
                }
            } else if (canalMessage.isDelete()) {
                // 删除
                Object bookId = canalMessage.getPrimaryKeyValue();
                if (bookId != null) {
                    log.info("从ES删除书籍: bookId={}", bookId);
                    elasticsearchSyncService.deleteBookFromEs(Long.parseLong(bookId.toString()));
                }
            }
        } catch (Exception e) {
            log.error("处理书籍同步消息失败", e);
            throw new RuntimeException("书籍同步失败", e);
        }
    }
    
    /**
     * 处理书评表变更
     */
    private void handlePostMessage(CanalMessage canalMessage) {
        try {
            if (canalMessage.isInsert() || canalMessage.isUpdate()) {
                // 新增或更新
                Object postId = canalMessage.getPrimaryKeyValue();
                if (postId != null) {
                    log.info("同步书评数据到ES: postId={}, operation={}", postId, canalMessage.getType());
                    elasticsearchSyncService.syncPostToEs(Long.parseLong(postId.toString()));
                }
            } else if (canalMessage.isDelete()) {
                // 删除
                Object postId = canalMessage.getPrimaryKeyValue();
                if (postId != null) {
                    log.info("从ES删除书评: postId={}", postId);
                    elasticsearchSyncService.deletePostFromEs(Long.parseLong(postId.toString()));
                }
            }
        } catch (Exception e) {
            log.error("处理书评同步消息失败", e);
            throw new RuntimeException("书评同步失败", e);
        }
    }
}