package com.booksphere.seckill.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 秒杀活动实体类
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("t_seckill_book")
public class SeckillBook {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 书籍ID
     */
    private Long bookId;
    
    /**
     * 书籍标题
     */
    private String title;
    
    /**
     * 封面图URL
     */
    private String cover;
    
    /**
     * 秒杀价格
     */
    private BigDecimal seckillPrice;
    
    /**
     * 原价
     */
    private BigDecimal originalPrice;
    
    /**
     * 秒杀库存
     */
    private Integer stock;
    
    /**
     * 已售数量
     */
    private Integer sold;
    
    /**
     * 秒杀开始时间
     */
    private LocalDateTime startTime;
    
    /**
     * 秒杀结束时间
     */
    private LocalDateTime endTime;
    
    /**
     * 状态: 0-未开始, 1-进行中, 2-已结束, 3-已下架
     */
    private Integer status;
    
    /**
     * 乐观锁版本号
     */
    @Version
    private Integer version;
    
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
     * 判断秒杀是否正在进行中
     */
    public boolean isActive() {
        LocalDateTime now = LocalDateTime.now();
        return status == 1 && now.isAfter(startTime) && now.isBefore(endTime);
    }
    
    /**
     * 判断秒杀是否已开始
     */
    public boolean isStarted() {
        LocalDateTime now = LocalDateTime.now();
        return now.isAfter(startTime);
    }
    
    /**
     * 判断秒杀是否已结束
     */
    public boolean isEnded() {
        LocalDateTime now = LocalDateTime.now();
        return status == 2 || now.isAfter(endTime);
    }
    
    /**
     * 判断是否有库存
     */
    public boolean hasStock() {
        return stock > 0;
    }
}