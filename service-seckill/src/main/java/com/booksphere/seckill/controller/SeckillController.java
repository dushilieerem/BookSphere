package com.booksphere.seckill.controller;

import com.booksphere.result.Result;
import com.booksphere.seckill.cache.LocalCacheManager;
import com.booksphere.seckill.dto.SeckillRequest;
import com.booksphere.seckill.dto.SeckillResponse;
import com.booksphere.seckill.service.RedisSeckillService;
import com.booksphere.seckill.service.SeckillOrderService;
import com.booksphere.seckill.service.SeckillService;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.UUID;

/**
 * 秒杀控制器
 * 整合四大防线
 */
@Slf4j
@RestController
@RequestMapping("/seckill")
public class SeckillController {
    
    @Value("${seckill.hidden-path-length:32}")
    private int hiddenPathLength;
    
    @Autowired
    private LocalCacheManager localCacheManager;
    
    @Autowired
    private RedisSeckillService redisSeckillService;
    
    @Autowired
    private SeckillOrderService seckillOrderService;
    
    @Autowired
    private SeckillService seckillService;
    
    /**
     * 获取动态秒杀路径（第一道防线：防脚本）
     * GET /seckill/path/{seckillId}
     */
    @GetMapping("/path/{seckillId}")
    public Result<String> getSeckillPath(@PathVariable Long seckillId,
                                         @RequestHeader("X-User-Id") Long userId,
                                         HttpServletRequest request) {
        try {
            log.info("🔑 获取秒杀路径 - seckillId: {}, userId: {}", seckillId, userId);
            
            // 1. 验证秒杀活动状态
            if (!seckillService.isSeckillActive(seckillId)) {
                return Result.error("秒杀活动未开始或已结束");
            }
            
            // 2. 验证用户是否已购买
            if (localCacheManager.isUserPurchased(userId, seckillId)) {
                return Result.error("您已经参与过本次秒杀");
            }
            
            // 3. 生成动态路径（防脚本）
            String dynamicPath = generateDynamicPath();
            
            // 4. 缓存路径（5秒有效）
            String pathKey = buildPathKey(userId, seckillId);
            // 这里简化处理，实际应该用Redis缓存
            
            log.info("✅ 生成秒杀路径成功 - userId: {}, seckillId: {}, path: {}", 
                    userId, seckillId, dynamicPath);
            
            return Result.success(dynamicPath);
            
        } catch (Exception e) {
            log.error("❌ 获取秒杀路径失败 - seckillId: {}, userId: {}, error: {}", 
                    seckillId, userId, e.getMessage(), e);
            return Result.error("获取秒杀路径失败");
        }
    }
    
    /**
     * 执行秒杀（核心接口）
     * POST /seckill/execute
     */
    @PostMapping("/execute")
    public Result<SeckillResponse> executeSeckill(@RequestBody SeckillRequest request,
                                                  @RequestHeader("X-User-Id") Long userId,
                                                  HttpServletRequest httpRequest) {
        Long seckillId = request.getSeckillId();
        String path = request.getPath();
        
        log.info("⚡ 秒杀请求进入 - seckillId: {}, userId: {}, path: {}", seckillId, userId, path);
        
        try {
            // ========== 第二道防线：JVM本地内存标记 ==========
            // 1. 检查本地售罄标记（Fail-Fast）
            if (localCacheManager.isSoldOut(seckillId)) {
                log.warn("⛔ 本地缓存已售罄 - seckillId: {}, userId: {}", seckillId, userId);
                return Result.error("商品已售罄");
            }
            
            // 2. 检查本地用户购买标记
            if (localCacheManager.isUserPurchased(userId, seckillId)) {
                log.warn("⛔ 本地缓存用户已购买 - seckillId: {}, userId: {}", seckillId, userId);
                return Result.error("您已经购买过该商品");
            }
            
            // 3. 检查本地活动状态
            if (!localCacheManager.isSeckillActive(seckillId)) {
                log.warn("⛔ 本地缓存活动未开始 - seckillId: {}, userId: {}", seckillId, userId);
                return Result.error("秒杀活动未开始或已结束");
            }
            
            // 4. 检查本地库存
            Integer localStock = localCacheManager.getStock(seckillId);
            if (localStock != null && localStock <= 0) {
                log.warn("⛔ 本地缓存库存不足 - seckillId: {}, userId: {}", seckillId, userId);
                localCacheManager.markSoldOut(seckillId);
                return Result.error("商品已售罄");
            }
            
            // ========== 验证动态路径（第一道防线） ==========
            if (!validatePath(userId, seckillId, path)) {
                log.warn("⛔ 动态路径验证失败 - seckillId: {}, userId: {}, path: {}", 
                        seckillId, userId, path);
                return Result.error("请求非法");
            }
            
            // ========== 第三道防线：Redis Lua脚本原子扣减 ==========
            RedisSeckillService.SeckillResult redisResult = 
                    redisSeckillService.executeSeckill(seckillId, userId);
            
            if (!redisResult.isSuccess()) {
                // 根据错误类型更新本地缓存
                handleRedisFailure(seckillId, userId, redisResult);
                return Result.error(redisResult.getMessage());
            }
            
            // Redis扣减成功
            String orderNo = redisResult.getOrderNo();
            
            // 更新本地缓存
            localCacheManager.markUserPurchased(userId, seckillId);
            
            // 更新本地库存
            Integer currentStock = redisSeckillService.getStock(seckillId);
            if (currentStock != null) {
                localCacheManager.updateStock(seckillId, currentStock);
                if (currentStock <= 0) {
                    localCacheManager.markSoldOut(seckillId);
                }
            }
            
            // ========== 第四道防线：RocketMQ异步创建订单 ==========
            boolean mqSent = seckillOrderService.sendOrderMessage(seckillId, userId, orderNo);
            
            if (!mqSent) {
                log.error("❌ 发送订单消息失败，需要回滚库存 - orderNo: {}", orderNo);
                // 发送MQ失败，回滚Redis库存
                redisSeckillService.rollbackStock(seckillId, userId, orderNo);
                localCacheManager.clearUserPurchased(userId, seckillId);
                return Result.error("系统繁忙，请稍后重试");
            }
            
            // 记录成功日志
            log.info("🎉 秒杀成功 - seckillId: {}, userId: {}, orderNo: {}", 
                    seckillId, userId, orderNo);
            
            // 构建响应
            SeckillResponse response = new SeckillResponse();
            response.setSuccess(true);
            response.setOrderNo(orderNo);
            response.setMessage("抢购成功，订单正在处理中...");
            response.setSeckillId(seckillId);
            response.setUserId(userId);
            
            return Result.success(response);
            
        } catch (Exception e) {
            log.error("❌ 秒杀执行异常 - seckillId: {}, userId: {}, error: {}", 
                    seckillId, userId, e.getMessage(), e);
            return Result.error("系统异常，请稍后重试");
        }
    }
    
    /**
     * 处理Redis扣减失败的情况
     */
    private void handleRedisFailure(Long seckillId, Long userId, 
                                   RedisSeckillService.SeckillResult redisResult) {
        switch (redisResult.getCode()) {
            case 4001: // 库存不足
                localCacheManager.markSoldOut(seckillId);
                break;
            case 4002: // 重复购买
                localCacheManager.markUserPurchased(userId, seckillId);
                break;
            case 4003: // 活动结束
                localCacheManager.clearSeckillActive(seckillId);
                break;
        }
    }
    
    /**
     * 生成动态路径
     */
    private String generateDynamicPath() {
        // 使用UUID + 时间戳 + 随机数
        String uuid = UUID.randomUUID().toString().replace("-", "");
        long timestamp = System.currentTimeMillis();
        int random = (int) (Math.random() * 10000);
        
        String raw = uuid + timestamp + random;
        if (raw.length() > hiddenPathLength) {
            return raw.substring(0, hiddenPathLength);
        }
        return raw;
    }
    
    /**
     * 构建路径key
     */
    private String buildPathKey(Long userId, Long seckillId) {
        return "seckill:path:" + userId + ":" + seckillId;
    }
    
    /**
     * 验证动态路径（简化实现）
     */
    private boolean validatePath(Long userId, Long seckillId, String path) {
        // 实际项目中应该：
        // 1. 从Redis获取缓存的路径
        // 2. 验证路径是否匹配
        // 3. 验证路径是否过期
        // 这里简化处理
        return StringUtils.isNotBlank(path) && path.length() == hiddenPathLength;
    }
    
    /**
     * 查询秒杀结果
     * GET /seckill/result/{orderNo}
     */
    @GetMapping("/result/{orderNo}")
    public Result<SeckillResponse> getSeckillResult(@PathVariable String orderNo,
                                                    @RequestHeader("X-User-Id") Long userId) {
        try {
            log.info("📋 查询秒杀结果 - orderNo: {}, userId: {}", orderNo, userId);
            
            SeckillResponse response = seckillOrderService.getOrderResult(orderNo, userId);
            
            if (response == null) {
                return Result.error("订单不存在");
            }
            
            return Result.success(response);
            
        } catch (Exception e) {
            log.error("❌ 查询秒杀结果失败 - orderNo: {}, userId: {}, error: {}", 
                    orderNo, userId, e.getMessage(), e);
            return Result.error("查询失败");
        }
    }
    
    /**
     * 获取秒杀活动列表
     * GET /seckill/list
     */
    @GetMapping("/list")
    public Result<?> getSeckillList() {
        try {
            return Result.success(seckillService.getActiveSeckills());
        } catch (Exception e) {
            log.error("❌ 获取秒杀列表失败: {}", e.getMessage(), e);
            return Result.error("获取列表失败");
        }
    }
    
    /**
     * 获取秒杀详情
     * GET /seckill/detail/{seckillId}
     */
    @GetMapping("/detail/{seckillId}")
    public Result<?> getSeckillDetail(@PathVariable Long seckillId) {
        try {
            return Result.success(seckillService.getSeckillDetail(seckillId));
        } catch (Exception e) {
            log.error("❌ 获取秒杀详情失败 - seckillId: {}, error: {}", seckillId, e.getMessage(), e);
            return Result.error("获取详情失败");
        }
    }
}