package com.booksphere.seckill.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.booksphere.seckill.entity.SeckillSuccess;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 秒杀成功记录Mapper
 */
@Mapper
public interface SeckillSuccessMapper extends BaseMapper<SeckillSuccess> {
    
    /**
     * 根据秒杀活动和用户查询记录
     */
    @Select("SELECT * FROM t_seckill_success WHERE seckill_id = #{seckillId} AND user_id = #{userId}")
    SeckillSuccess selectBySeckillAndUser(
            @Param("seckillId") Long seckillId,
            @Param("userId") Long userId);
    
    /**
     * 查询秒杀活动的成功记录
     */
    @Select("SELECT * FROM t_seckill_success WHERE seckill_id = #{seckillId} ORDER BY create_time DESC")
    List<SeckillSuccess> selectBySeckillId(@Param("seckillId") Long seckillId);
    
    /**
     * 查询用户的秒杀成功记录
     */
    @Select("SELECT * FROM t_seckill_success WHERE user_id = #{userId} ORDER BY create_time DESC")
    List<SeckillSuccess> selectByUserId(@Param("userId") Long userId);
    
    /**
     * 统计秒杀活动的成功数量
     */
    @Select("SELECT COUNT(*) FROM t_seckill_success WHERE seckill_id = #{seckillId}")
    int countBySeckillId(@Param("seckillId") Long seckillId);
    
    /**
     * 更新记录状态
     */
    @Select("UPDATE t_seckill_success SET status = #{status}, order_id = #{orderId} " +
            "WHERE seckill_id = #{seckillId} AND user_id = #{userId}")
    int updateStatus(
            @Param("seckillId") Long seckillId,
            @Param("userId") Long userId,
            @Param("status") Integer status,
            @Param("orderId") Long orderId);
}