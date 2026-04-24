package com.booksphere.seckill.mq;

import com.booksphere.seckill.dto.SeckillOrderMessage;
import com.booksphere.seckill.service.SeckillOrderServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 秒杀延迟消息消费者
 * 监听15分钟未支付的订单，自动取消并回滚库存
 */
@Slf4j
@Service
@RocketMQMessageListener(
        topic = "seckill-delay-topic",
        consumerGroup = "seckill-delay-consumer-group",
        consumeThreadMax = 2, // 2个消费线程
        maxReconsumeTimes = 3 // 最大重试3次
)
public class SeckillDelayConsumer implements RocketMQListener<SeckillOrderMessage> {
    
    @Autowired
    private SeckillOrderServiceImpl seckillOrderService;
    
    @Override
    public void onMessage(SeckillOrderMessage message) {
        Long seckillId = message.getSeckillId();
        Long userId = message.getUserId();
        String orderNo = message.getOrderNo();
        
        log.info("⏰ 收到秒杀延迟消息 - seckillId: {}, userId: {}, orderNo: {}", 
                seckillId, userId, orderNo);
        
        try {
            // 检查订单是否已支付
            boolean needCancel = checkOrderNeedCancel(orderNo);
            
            if (needCancel) {
                // 自动取消订单
                boolean success = seckillOrderService.cancelOrder(orderNo);
                
                if (success) {
                    log.info("✅ 订单自动取消成功 - orderNo: {}", orderNo);
                } else {
                    log.error("❌ 订单自动取消失败 - orderNo: {}", orderNo);
                    // 取消失败，抛出异常让RocketMQ重试
                    throw new RuntimeException("订单取消失败");
                }
            } else {
                log.info("✅ 订单已支付，无需取消 - orderNo: {}", orderNo);
            }
            
        } catch (Exception e) {
            log.error("❌ 处理秒杀延迟消息失败 - orderNo: {}, error: {}", orderNo, e.getMessage(), e);
            
            // 增加重试次数
            message.setRetryCount(message.getRetryCount() + 1);
            
            // 如果重试次数未超限，抛出异常让RocketMQ重试
            if (message.getRetryCount() < 3) {
                throw new RuntimeException("延迟消息处理失败，等待重试: " + e.getMessage());
            } else {
                // 重试次数超限，记录错误日志，人工介入
                log.error("🚨 延迟消息处理重试超限，需要人工介入 - orderNo: {}, error: {}", orderNo, e.getMessage());
                // 这里可以发送告警通知
            }
        }
    }
    
    /**
     * 检查订单是否需要取消
     */
    private boolean checkOrderNeedCancel(String orderNo) {
        try {
            // 查询订单状态
            // 这里简化处理，实际应该查询数据库
            // 假设订单状态为0（待支付）时需要取消
            return true;
            
        } catch (Exception e) {
            log.error("❌ 检查订单状态失败 - orderNo: {}, error: {}", orderNo, e.getMessage());
            // 查询失败时，默认需要取消（安全策略）
            return true;
        }
    }
}