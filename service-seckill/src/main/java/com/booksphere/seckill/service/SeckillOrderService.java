package com.booksphere.seckill.service;

import com.booksphere.seckill.dto.SeckillOrderMessage;
import com.booksphere.seckill.dto.SeckillResponse;
import com.booksphere.seckill.entity.SeckillBook;
import com.booksphere.seckill.entity.SeckillOrder;
import com.booksphere.seckill.entity.SeckillSuccess;
import com.booksphere.seckill.mapper.SeckillBookMapper;
import com.booksphere.seckill.mapper.SeckillOrderMapper;
import com.booksphere.seckill.mapper.SeckillSuccessMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 秒杀订单服务
 * 第四道防线：RocketMQ异步创建订单
 */
@Slf4j
@Service
public class SeckillOrderService {
    
    @Autowired
    private RocketMQTemplate rocketMQTemplate;
    
    @Autowired
    private SeckillBookMapper seckillBookMapper;
    
    @Autowired
    private SeckillOrderMapper seckillOrderMapper;
    
    @Autowired
    private SeckillSuccessMapper seckillSuccessMapper;
    
    @Autowired
    private RedisSeckillService redisSeckillService;
    
    /**
     * 秒杀订单Topic
     */
    private static final String SECKILL_ORDER_TOPIC = "seckill-order-topic";
    
    /**
     * 延迟订单Topic（用于15分钟未支付取消）
     */
    private static final String SECKILL_DELAY_TOPIC = "seckill-delay-topic";
    
    /**
     * 发送订单消息到RocketMQ
     */
    public boolean sendOrderMessage(Long seckillId, Long userId, String orderNo) {
        try {
            log.info("🚀 发送秒杀订单消息到RocketMQ - seckillId: {}, userId: {}, orderNo: {}", 
                    seckillId, userId, orderNo);
            
            SeckillOrderMessage message = new SeckillOrderMessage(seckillId, userId, orderNo);
            
            Message<SeckillOrderMessage> mqMessage = MessageBuilder
                    .withPayload(message)
                    .setHeader("KEYS", message.getMessageId())
                    .build();
            
            // 发送同步消息，确保消息投递成功
            rocketMQTemplate.syncSend(SECKILL_ORDER_TOPIC, mqMessage);
            
            log.info("✅ 秒杀订单消息发送成功 - orderNo: {}", orderNo);
            return true;
            
        } catch (Exception e) {
            log.error("❌ 发送秒杀订单消息失败 - seckillId: {}, userId: {}, error: {}", 
                    seckillId, userId, e.getMessage(), e);
            return false;
        }
    }
    
    /**
     * 发送延迟消息（用于15分钟未支付取消）
     */
    public boolean sendDelayMessage(String orderNo, Long seckillId, Long userId, int delayLevel) {
        try {
            log.info("⏰ 发送延迟消息 - orderNo: {}, delayLevel: {}", orderNo, delayLevel);
            
            SeckillOrderMessage message = new SeckillOrderMessage(seckillId, userId, orderNo);
            
            Message<SeckillOrderMessage> mqMessage = MessageBuilder
                    .withPayload(message)
                    .setHeader("KEYS", message.getMessageId())
                    .build();
            
            rocketMQTemplate.syncSend(SECKILL_DELAY_TOPIC, mqMessage, 3000, delayLevel);
            
            log.info("✅ 延迟消息发送成功 - orderNo: {}", orderNo);
            return true;
            
        } catch (Exception e) {
            log.error("❌ 发送延迟消息失败 - orderNo: {}, error: {}", orderNo, e.getMessage(), e);
            return false;
        }
    }
    
    /**
     * 创建订单（数据库落盘）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean createOrder(Long seckillId, Long userId, String orderNo) {
        try {
            log.info("💾 开始创建订单 - seckillId: {}, userId: {}, orderNo: {}", 
                    seckillId, userId, orderNo);
            
            // 1. 查询秒杀活动信息
            SeckillBook seckillBook = seckillBookMapper.selectById(seckillId);
            if (seckillBook == null) {
                log.error("❌ 秒杀活动不存在 - seckillId: {}", seckillId);
                return false;
            }
            
            // 2. 创建秒杀订单
            SeckillOrder order = new SeckillOrder();
            order.setOrderNo(orderNo);
            order.setUserId(userId);
            order.setSeckillId(seckillId);
            order.setBookId(seckillBook.getBookId());
            order.setSeckillPrice(seckillBook.getSeckillPrice());
            order.setStatus(0); // 待支付
            
            // 设置过期时间（15分钟）
            LocalDateTime now = LocalDateTime.now();
            order.setExpireTime(now.plusMinutes(15));
            
            int insertResult = seckillOrderMapper.insert(order);
            if (insertResult <= 0) {
                log.error("❌ 插入订单失败 - orderNo: {}", orderNo);
                throw new RuntimeException("创建订单失败");
            }
            
            // 3. 更新秒杀成功记录
            SeckillSuccess successRecord = new SeckillSuccess();
            successRecord.setSeckillId(seckillId);
            successRecord.setUserId(userId);
            successRecord.setOrderId(order.getId());
            successRecord.setStatus(1); // 已下单
            
            seckillSuccessMapper.insert(successRecord);
            
            // 4. 发送延迟消息（15分钟后检查支付状态）
            // delayLevel 16 = 15分钟
            sendDelayMessage(orderNo, seckillId, userId, 16);
            
            log.info("✅ 订单创建成功 - orderId: {}, orderNo: {}", order.getId(), orderNo);
            return true;
            
        } catch (Exception e) {
            log.error("❌ 创建订单失败 - seckillId: {}, userId: {}, orderNo: {}, error: {}", 
                    seckillId, userId, orderNo, e.getMessage(), e);
            throw e; // 抛出异常触发事务回滚
        }
    }
    
    /**
     * 取消订单（15分钟未支付）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelOrder(String orderNo) {
        try {
            log.info("🔄 开始取消订单 - orderNo: {}", orderNo);
            
            // 1. 查询订单
            SeckillOrder order = seckillOrderMapper.selectByOrderNo(orderNo);
            if (order == null) {
                log.error("❌ 订单不存在 - orderNo: {}", orderNo);
                return false;
            }
            
            // 2. 检查订单状态
            if (order.getStatus() != 0) {
                log.warn("⚠️ 订单状态不可取消 - orderNo: {}, status: {}", orderNo, order.getStatus());
                return false;
            }
            
            // 3. 更新订单状态
            order.setStatus(2); // 已取消
            order.setCancelTime(LocalDateTime.now());
            seckillOrderMapper.updateById(order);
            
            // 4. 回滚Redis库存
            boolean rollbackSuccess = redisSeckillService.rollbackStock(
                    order.getSeckillId(), order.getUserId(), orderNo);
            
            if (!rollbackSuccess) {
                log.error("❌ 回滚Redis库存失败 - orderNo: {}", orderNo);
                // 这里可以记录告警，需要人工干预
            }
            
            // 5. 更新秒杀成功记录状态
            SeckillSuccess successRecord = seckillSuccessMapper.selectBySeckillAndUser(
                    order.getSeckillId(), order.getUserId());
            if (successRecord != null) {
                successRecord.setStatus(2); // 已取消
                seckillSuccessMapper.updateById(successRecord);
            }
            
            log.info("✅ 订单取消成功 - orderNo: {}", orderNo);
            return true;
            
        } catch (Exception e) {
            log.error("❌ 取消订单失败 - orderNo: {}, error: {}", orderNo, e.getMessage(), e);
            return false;
        }
    }
    
    /**
     * 支付订单
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean payOrder(String orderNo) {
        try {
            log.info("💰 开始支付订单 - orderNo: {}", orderNo);
            
            // 1. 查询订单
            SeckillOrder order = seckillOrderMapper.selectByOrderNo(orderNo);
            if (order == null) {
                log.error("❌ 订单不存在 - orderNo: {}", orderNo);
                return false;
            }
            
            // 2. 检查订单状态
            if (!order.canPay()) {
                log.warn("⚠️ 订单不可支付 - orderNo: {}, status: {}, expired: {}", 
                        orderNo, order.getStatus(), order.isExpired());
                return false;
            }
            
            // 3. 更新订单状态
            order.setStatus(1); // 已支付
            order.setPayTime(LocalDateTime.now());
            seckillOrderMapper.updateById(order);
            
            // 4. 更新秒杀成功记录状态
            SeckillSuccess successRecord = seckillSuccessMapper.selectBySeckillAndUser(
                    order.getSeckillId(), order.getUserId());
            if (successRecord != null) {
                successRecord.setStatus(2); // 已支付
                seckillSuccessMapper.updateById(successRecord);
            }
            
            // 5. 更新秒杀活动已售数量
            SeckillBook seckillBook = seckillBookMapper.selectById(order.getSeckillId());
            if (seckillBook != null) {
                seckillBook.setSold(seckillBook.getSold() + 1);
                seckillBookMapper.updateById(seckillBook);
            }
            
            log.info("✅ 订单支付成功 - orderNo: {}", orderNo);
            return true;
            
        } catch (Exception e) {
            log.error("❌ 支付订单失败 - orderNo: {}, error: {}", orderNo, e.getMessage(), e);
            return false;
        }
    }
    
    /**
     * 查询订单结果
     */
    public SeckillResponse getOrderResult(String orderNo, Long userId) {
        try {
            // 1. 查询订单
            SeckillOrder order = seckillOrderMapper.selectByOrderNo(orderNo);
            if (order == null) {
                return null;
            }
            
            // 2. 验证用户权限
            if (!order.getUserId().equals(userId)) {
                log.warn("⚠️ 用户无权访问此订单 - orderNo: {}, userId: {}, orderUserId: {}", 
                        orderNo, userId, order.getUserId());
                return null;
            }
            
            // 3. 查询秒杀活动信息
            SeckillBook seckillBook = seckillBookMapper.selectById(order.getSeckillId());
            
            // 4. 构建响应
            SeckillResponse response = new SeckillResponse();
            response.setSuccess(true);
            response.setOrderNo(orderNo);
            response.setSeckillId(order.getSeckillId());
            response.setUserId(order.getUserId());
            response.setBookId(order.getBookId());
            response.setSeckillPrice(order.getSeckillPrice());
            response.setOrderStatus(order.getStatus());
            response.setCreateTime(order.getCreateTime());
            response.setExpireTime(order.getExpireTime());
            response.setPayTime(order.getPayTime());
            
            // 设置状态描述
            response.setOrderStatusDesc(getOrderStatusDesc(order.getStatus()));
            
            if (seckillBook != null) {
                response.setBookTitle(seckillBook.getTitle());
                response.setCover(seckillBook.getCover());
            }
            
            // 根据状态设置消息
            if (order.getStatus() == 0) {
                response.setMessage("订单待支付，请在15分钟内完成支付");
            } else if (order.getStatus() == 1) {
                response.setMessage("支付成功，书籍已添加到您的账户");
            } else if (order.getStatus() == 2) {
                response.setMessage("订单已取消");
            }
            
            return response;
            
        } catch (Exception e) {
            log.error("❌ 查询订单结果失败 - orderNo: {}, userId: {}, error: {}", 
                    orderNo, userId, e.getMessage(), e);
            return null;
        }
    }
    
    /**
     * 获取订单状态描述
     */
    private String getOrderStatusDesc(Integer status) {
        switch (status) {
            case 0: return "待支付";
            case 1: return "已支付";
            case 2: return "已取消";
            case 3: return "已退款";
            default: return "未知状态";
        }
    }
    
    /**
     * 生成订单号
     */
    public String generateOrderNo() {
        // 格式：SK + 时间戳 + 随机数
        long timestamp = System.currentTimeMillis();
        int random = (int) (Math.random() * 1000000);
        return String.format("SK%013d%06d", timestamp, random);
    }
}