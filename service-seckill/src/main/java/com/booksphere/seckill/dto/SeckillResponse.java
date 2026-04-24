package com.booksphere.seckill.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 秒杀响应DTO
 */
@Data
public class SeckillResponse {
    
    /**
     * 是否成功
     */
    private boolean success;
    
    /**
     * 订单号
     */
    private String orderNo;
    
    /**
     * 消息
     */
    private String message;
    
    /**
     * 秒杀活动ID
     */
    private Long seckillId;
    
    /**
     * 用户ID
     */
    private Long userId;
    
    /**
     * 书籍ID
     */
    private Long bookId;
    
    /**
     * 书籍标题
     */
    private String bookTitle;
    
    /**
     * 封面图
     */
    private String cover;
    
    /**
     * 秒杀价格
     */
    private BigDecimal seckillPrice;
    
    /**
     * 订单状态
     */
    private Integer orderStatus;
    
    /**
     * 订单状态描述
     */
    private String orderStatusDesc;
    
    /**
     * 创建时间
     */
    private LocalDateTime createTime;
    
    /**
     * 过期时间
     */
    private LocalDateTime expireTime;
    
    /**
     * 支付时间
     */
    private LocalDateTime payTime;
}