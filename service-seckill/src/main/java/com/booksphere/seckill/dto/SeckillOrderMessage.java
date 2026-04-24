package com.booksphere.seckill.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 秒杀订单消息
 * 用于RocketMQ异步创建订单
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SeckillOrderMessage implements Serializable {
    
    /**
     * 消息ID
     */
    private String messageId;
    
    /**
     * 秒杀活动ID
     */
    private Long seckillId;
    
    /**
     * 用户ID
     */
    private Long userId;
    
    /**
     * 订单号
     */
    private String orderNo;
    
    /**
     * 创建时间戳
     */
    private Long timestamp;
    
    /**
     * 重试次数
     */
    private Integer retryCount = 0;
    
    public SeckillOrderMessage(Long seckillId, Long userId, String orderNo) {
        this.seckillId = seckillId;
        this.userId = userId;
        this.orderNo = orderNo;
        this.timestamp = System.currentTimeMillis();
        this.messageId = "seckill_order_" + orderNo + "_" + timestamp;
    }
}