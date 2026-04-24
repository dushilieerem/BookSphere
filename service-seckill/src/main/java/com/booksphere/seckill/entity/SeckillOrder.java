package com.booksphere.seckill.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 秒杀订单实体类
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("t_seckill_order")
public class SeckillOrder {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 订单号（唯一）
     */
    private String orderNo;
    
    /**
     * 用户ID
     */
    private Long userId;
    
    /**
     * 秒杀活动ID
     */
    private Long seckillId;
    
    /**
     * 书籍ID
     */
    private Long bookId;
    
    /**
     * 秒杀价格
     */
    private BigDecimal seckillPrice;
    
    /**
     * 状态: 0-待支付, 1-已支付, 2-已取消, 3-已退款
     */
    private Integer status;
    
    /**
     * 支付时间
     */
    private LocalDateTime payTime;
    
    /**
     * 取消时间
     */
    private LocalDateTime cancelTime;
    
    /**
     * 订单过期时间（15分钟）
     */
    private LocalDateTime expireTime;
    
    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    
    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
    
    /**
     * 判断订单是否已过期
     */
    public boolean isExpired() {
        return LocalDateTime.now().isAfter(expireTime);
    }
    
    /**
     * 判断订单是否可支付
     */
    public boolean canPay() {
        return status == 0 && !isExpired();
    }
    
    /**
     * 判断订单是否可取消
     */
    public boolean canCancel() {
        return status == 0 && !isExpired();
    }
}