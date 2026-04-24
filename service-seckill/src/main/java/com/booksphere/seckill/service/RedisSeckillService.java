package com.booksphere.seckill.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scripting.support.ResourceScriptSource;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.util.Arrays;
import java.util.List;

/**
 * Redis秒杀服务
 * 第三道防线：Redis + Lua脚本原子扣减
 */
@Slf4j
@Service
public class RedisSeckillService {
    
    @Value("${seckill.order-expire-minutes:15}")
    private int orderExpireMinutes;
    
    @Autowired
    private RedisTemplate<String, Object> redisTemplate;
    
    // Lua脚本
    private DefaultRedisScript<List> seckillScript;
    private DefaultRedisScript<Long> rollbackScript;
    
    /**
     * 初始化Lua脚本
     */
    @PostConstruct
    public void init() {
        // 加载秒杀脚本
        seckillScript = new DefaultRedisScript<>();
        seckillScript.setScriptSource(new ResourceScriptSource(
                new ClassPathResource("lua/seckill.lua")));
        seckillScript.setResultType(List.class);
        
        // 加载回滚脚本
        rollbackScript = new DefaultRedisScript<>();
        rollbackScript.setScriptSource(new ResourceScriptSource(
                new ClassPathResource("lua/rollback.lua")));
        rollbackScript.setResultType(Long.class);
        
        log.info("✅ Redis秒杀服务初始化完成，Lua脚本加载成功");
    }
    
    /**
     * 构建库存key
     */
    public String buildStockKey(Long seckillId) {
        return "seckill:stock:" + seckillId;
    }
    
    /**
     * 构建用户购买记录key
     */
    public String buildUserKey(Long seckillId) {
        return "seckill:user:" + seckillId;
    }
    
    /**
     * 预热库存到Redis
     */
    public boolean preheatStock(Long seckillId, Integer stock) {
        try {
            String stockKey = buildStockKey(seckillId);
            String userKey = buildUserKey(seckillId);
            
            // 设置库存
            redisTemplate.opsForValue().set(stockKey, stock);
            
            // 设置过期时间（活动结束后自动清理）
            long expireSeconds = 24 * 60 * 60; // 24小时
            redisTemplate.expire(stockKey, expireSeconds, java.util.concurrent.TimeUnit.SECONDS);
            redisTemplate.expire(userKey, expireSeconds, java.util.concurrent.TimeUnit.SECONDS);
            
            log.info("🔥 预热库存到Redis - seckillId: {}, stock: {}", seckillId, stock);
            return true;
            
        } catch (Exception e) {
            log.error("❌ 预热库存失败 - seckillId: {}, error: {}", seckillId, e.getMessage(), e);
            return false;
        }
    }
    
    /**
     * 执行秒杀扣减（核心方法）
     */
    public SeckillResult executeSeckill(Long seckillId, Long userId) {
        try {
            String stockKey = buildStockKey(seckillId);
            String userKey = buildUserKey(seckillId);
            
            // 当前时间戳（毫秒）
            long currentTime = System.currentTimeMillis();
            // 订单过期时间（秒）
            int expireSeconds = orderExpireMinutes * 60;
            
            // 执行Lua脚本
            List<Object> result = redisTemplate.execute(
                    seckillScript,
                    Arrays.asList(stockKey, userKey),
                    userId, currentTime, expireSeconds
            );
            
            if (result == null || result.isEmpty()) {
                log.error("❌ Lua脚本执行返回空结果 - seckillId: {}, userId: {}", seckillId, userId);
                return SeckillResult.error("系统异常");
            }
            
            // 解析结果
            Object firstResult = result.get(0);
            
            if (firstResult instanceof Long) {
                long code = (Long) firstResult;
                return parseResult(code, seckillId, userId);
            } else if (firstResult instanceof List) {
                // 成功返回 [1, orderNo]
                List<?> successResult = (List<?>) firstResult;
                if (successResult.size() >= 2 && successResult.get(0).equals(1L)) {
                    String orderNo = (String) successResult.get(1);
                    log.info("✅ 秒杀成功 - seckillId: {}, userId: {}, orderNo: {}", 
                            seckillId, userId, orderNo);
                    return SeckillResult.success(orderNo);
                }
            }
            
            log.error("❌ Lua脚本返回格式异常 - result: {}", result);
            return SeckillResult.error("系统异常");
            
        } catch (Exception e) {
            log.error("❌ 执行秒杀扣减失败 - seckillId: {}, userId: {}, error: {}", 
                    seckillId, userId, e.getMessage(), e);
            return SeckillResult.error("系统异常");
        }
    }
    
    /**
     * 解析Lua脚本返回结果
     */
    private SeckillResult parseResult(long code, Long seckillId, Long userId) {
        switch ((int) code) {
            case 1:
                // 理论上不会走到这里，成功应该返回列表
                return SeckillResult.error("系统异常");
            case 0:
                log.warn("⛔ 库存不足 - seckillId: {}, userId: {}", seckillId, userId);
                return SeckillResult.stockEmpty();
            case -1:
                log.warn("⛔ 重复购买 - seckillId: {}, userId: {}", seckillId, userId);
                return SeckillResult.repeatPurchase();
            case -2:
                log.warn("⛔ 活动未开始或已结束 - seckillId: {}, userId: {}", seckillId, userId);
                return SeckillResult.activityEnded();
            case -3:
                log.error("❌ 系统异常 - seckillId: {}, userId: {}", seckillId, userId);
                return SeckillResult.error("系统异常");
            default:
                log.error("❌ 未知返回码 - code: {}, seckillId: {}, userId: {}", code, seckillId, userId);
                return SeckillResult.error("系统异常");
        }
    }
    
    /**
     * 回滚库存（用于订单取消）
     */
    public boolean rollbackStock(Long seckillId, Long userId, String orderNo) {
        try {
            String stockKey = buildStockKey(seckillId);
            String userKey = buildUserKey(seckillId);
            
            // 执行回滚脚本
            Long result = redisTemplate.execute(
                    rollbackScript,
                    Arrays.asList(stockKey, userKey),
                    userId, orderNo
            );
            
            if (result == null) {
                log.error("❌ 回滚脚本执行返回空结果");
                return false;
            }
            
            switch (result.intValue()) {
                case 1:
                    log.info("🔄 库存回滚成功 - seckillId: {}, userId: {}, orderNo: {}", 
                            seckillId, userId, orderNo);
                    return true;
                case 0:
                    log.warn("⚠️ 用户未购买，无需回滚 - seckillId: {}, userId: {}", seckillId, userId);
                    return true; // 无需回滚也算成功
                case -1:
                    log.warn("⚠️ 库存key不存在 - seckillId: {}", seckillId);
                    return false;
                default:
                    log.error("❌ 回滚失败，未知返回码 - code: {}", result);
                    return false;
            }
            
        } catch (Exception e) {
            log.error("❌ 回滚库存失败 - seckillId: {}, userId: {}, error: {}", 
                    seckillId, userId, e.getMessage(), e);
            return false;
        }
    }
    
    /**
     * 获取Redis中的库存
     */
    public Integer getStock(Long seckillId) {
        try {
            String stockKey = buildStockKey(seckillId);
            Object stockObj = redisTemplate.opsForValue().get(stockKey);
            
            if (stockObj instanceof Integer) {
                return (Integer) stockObj;
            } else if (stockObj instanceof String) {
                return Integer.parseInt((String) stockObj);
            } else if (stockObj instanceof Long) {
                return ((Long) stockObj).intValue();
            }
            
            return null;
            
        } catch (Exception e) {
            log.error("❌ 获取Redis库存失败 - seckillId: {}, error: {}", seckillId, e.getMessage());
            return null;
        }
    }
    
    /**
     * 检查用户是否已购买（Redis层面）
     */
    public boolean hasPurchased(Long seckillId, Long userId) {
        try {
            String userKey = buildUserKey(seckillId);
            Boolean isMember = redisTemplate.opsForSet().isMember(userKey, userId);
            return Boolean.TRUE.equals(isMember);
            
        } catch (Exception e) {
            log.error("❌ 检查用户购买状态失败 - seckillId: {}, userId: {}, error: {}", 
                    seckillId, userId, e.getMessage());
            return false;
        }
    }
    
    /**
     * 秒杀结果封装类
     */
    public static class SeckillResult {
        private boolean success;
        private String orderNo;
        private String message;
        private int code;
        
        // 成功
        public static SeckillResult success(String orderNo) {
            SeckillResult result = new SeckillResult();
            result.success = true;
            result.orderNo = orderNo;
            result.message = "抢购成功";
            result.code = 200;
            return result;
        }
        
        // 库存不足
        public static SeckillResult stockEmpty() {
            SeckillResult result = new SeckillResult();
            result.success = false;
            result.message = "商品已售罄";
            result.code = 4001;
            return result;
        }
        
        // 重复购买
        public static SeckillResult repeatPurchase() {
            SeckillResult result = new SeckillResult();
            result.success = false;
            result.message = "您已经购买过该商品";
            result.code = 4002;
            return result;
        }
        
        // 活动结束
        public static SeckillResult activityEnded() {
            SeckillResult result = new SeckillResult();
            result.success = false;
            result.message = "活动已结束";
            result.code = 4003;
            return result;
        }
        
        // 系统错误
        public static SeckillResult error(String message) {
            SeckillResult result = new SeckillResult();
            result.success = false;
            result.message = message;
            result.code = 5000;
            return result;
        }
        
        // Getters
        public boolean isSuccess() { return success; }
        public String getOrderNo() { return orderNo; }
        public String getMessage() { return message; }
        public int getCode() { return code; }
    }
}