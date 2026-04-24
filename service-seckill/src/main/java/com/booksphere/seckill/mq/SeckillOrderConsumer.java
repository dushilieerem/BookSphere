package com.booksphere.seckill.mq;

import com.booksphere.seckill.dto.SeckillOrderMessage;
import com.booksphere.seckill.service.SeckillOrderServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 秒杀订单消费者
 * 监听订单创建消息，异步落盘数据库
 */
@Slf4j
@Service
@RocketMQMessageListener(
        topic = "seckill-order-topic",
        consumerGroup = "seckill-order-consumer-group",
        consumeThreadMax = 4, // 4个消费线程
        maxReconsumeTimes = 3 // 最大重试3次
)
public class SeckillOrderConsumer implements RocketMQListener<SeckillOrderMessage> {
    
    @Autowired
    private SeckillOrderServiceImpl seckillOrderService;
    
    @Override
    public void onMessage(SeckillOrderMessage message) {
        Long seckillId = message.getSeckillId();
        Long userId = message.getUserId();
        String orderNo = message.getOrderNo();
        
        log.info("📨 收到秒杀订单消息 - seckillId: {}, userId: {}, orderNo: {}, retry: {}", 
                seckillId, userId, orderNo, message.getRetryCount());
        
        try {
            // 创建订单（数据库落盘）
            boolean success = seckillOrderService.createOrder(seckillId, userId, orderNo);
            
            if (success) {
                log.info("✅ 订单创建成功 - orderNo: {}", orderNo);
            } else {
                log.error("❌ 订单创建失败 - orderNo: {}", orderNo);
                // 创建失败，抛出异常让RocketMQ重试
                throw new RuntimeException("订单创建失败");
            }
            
        } catch (Exception e) {
            log.error("❌ 处理秒杀订单消息失败 - orderNo: {}, error: {}", orderNo, e.getMessage(), e);
            
            // 增加重试次数
            message.setRetryCount(message.getRetryCount() + 1);
            
            // 如果重试次数未超限，抛出异常让RocketMQ重试
            if (message.getRetryCount() < 3) {
                throw new RuntimeException("订单处理失败，等待重试: " + e.getMessage());
            } else {
                // 重试次数超限，记录错误日志，人工介入
                log.error("🚨 订单处理重试超限，需要人工介入 - orderNo: {}, error: {}", orderNo, e.getMessage());
                // 这里可以发送告警通知
            }
        }
    }
}