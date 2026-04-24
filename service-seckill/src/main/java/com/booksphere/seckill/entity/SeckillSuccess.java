package com.booksphere.seckill.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 秒杀成功记录实体类
 * 用于防重复购买
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("t_seckill_success")
public class SeckillSuccess {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 秒杀活动ID
     */
    private Long seckillId;
    
    /**
     * 用户ID
     */
    private Long userId;
    
    /**
     * 订单ID
     */
    private Long orderId;
    
    /**
     * 状态: 0-秒杀成功, 1-已下单, 2-已支付
     */
    private Integer status;
    
    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}