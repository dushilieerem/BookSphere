package com.booksphere.seckill.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.booksphere.seckill.entity.SeckillOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 秒杀订单Mapper
 */
@Mapper
public interface SeckillOrderMapper extends BaseMapper<SeckillOrder> {
    
    /**
     * 根据订单号查询订单
     */
    @Select("SELECT * FROM t_seckill_order WHERE order_no = #{orderNo}")
    SeckillOrder selectByOrderNo(@Param("orderNo") String orderNo);
    
    /**
     * 查询用户的秒杀订单
     */
    @Select("SELECT * FROM t_seckill_order WHERE user_id = #{userId} ORDER BY create_time DESC")
    List<SeckillOrder> selectByUserId(@Param("userId") Long userId);
    
    /**
     * 查询秒杀活动的订单
     */
    @Select("SELECT * FROM t_seckill_order WHERE seckill_id = #{seckillId} ORDER BY create_time DESC")
    List<SeckillOrder> selectBySeckillId(@Param("seckillId") Long seckillId);
    
    /**
     * 查询待支付的订单
     */
    @Select("SELECT * FROM t_seckill_order WHERE status = 0 AND expire_time > #{now} ORDER BY create_time ASC")
    List<SeckillOrder> selectPendingOrders(@Param("now") LocalDateTime now);
    
    /**
     * 查询已过期的订单
     */
    @Select("SELECT * FROM t_seckill_order WHERE status = 0 AND expire_time <= #{now} ORDER BY expire_time ASC")
    List<SeckillOrder> selectExpiredOrders(@Param("now") LocalDateTime now);
    
    /**
     * 批量更新订单状态为已取消
     */
    @Update("UPDATE t_seckill_order SET status = 2, cancel_time = #{cancelTime} " +
            "WHERE id IN (${ids}) AND status = 0")
    int batchCancelOrders(@Param("ids") String ids, @Param("cancelTime") LocalDateTime cancelTime);
    
    /**
     * 更新订单支付状态
     */
    @Update("UPDATE t_seckill_order SET status = 1, pay_time = #{payTime} " +
            "WHERE order_no = #{orderNo} AND status = 0")
    int updateOrderPaid(@Param("orderNo") String orderNo, @Param("payTime") LocalDateTime payTime);
}