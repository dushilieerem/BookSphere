package com.booksphere.seckill.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.booksphere.seckill.entity.SeckillBook;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 秒杀活动Mapper
 */
@Mapper
public interface SeckillBookMapper extends BaseMapper<SeckillBook> {
    
    /**
     * 根据订单号查询订单
     */
    @Select("SELECT * FROM t_seckill_order WHERE order_no = #{orderNo}")
    SeckillBook selectByOrderNo(@Param("orderNo") String orderNo);
    
    /**
     * 查询即将开始的秒杀活动（用于预热）
     */
    @Select("SELECT * FROM t_seckill_book " +
            "WHERE status = 0 " +
            "AND start_time BETWEEN #{now} AND #{preheatTime} " +
            "ORDER BY start_time ASC")
    List<SeckillBook> selectUpcomingSeckills(
            @Param("now") LocalDateTime now,
            @Param("preheatTime") LocalDateTime preheatTime);
    
    /**
     * 查询进行中的秒杀活动
     */
    @Select("SELECT * FROM t_seckill_book " +
            "WHERE status = 1 " +
            "AND start_time <= #{now} " +
            "AND end_time > #{now} " +
            "ORDER BY start_time ASC")
    List<SeckillBook> selectActiveSeckills(@Param("now") LocalDateTime now);
    
    /**
     * 查询已结束的秒杀活动
     */
    @Select("SELECT * FROM t_seckill_book " +
            "WHERE status IN (0, 1) " +
            "AND end_time <= #{now} " +
            "ORDER BY end_time DESC")
    List<SeckillBook> selectEndedSeckills(@Param("now") LocalDateTime now);
    
    /**
     * 乐观锁扣减库存
     */
    @Select("UPDATE t_seckill_book " +
            "SET stock = stock - 1, sold = sold + 1, version = version + 1 " +
            "WHERE id = #{id} AND stock > 0 AND version = #{version}")
    int decrementStockWithOptimisticLock(
            @Param("id") Long id,
            @Param("version") Integer version);
}