package com.booksphere.seckill.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;

/**
 * 秒杀请求DTO
 */
@Data
public class SeckillRequest {
    
    /**
     * 秒杀活动ID
     */
    @NotNull(message = "秒杀活动ID不能为空")
    private Long seckillId;
    
    /**
     * 动态路径（防脚本）
     */
    @NotNull(message = "动态路径不能为空")
    private String path;
}