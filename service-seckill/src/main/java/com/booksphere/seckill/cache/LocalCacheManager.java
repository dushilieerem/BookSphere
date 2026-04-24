package com.booksphere.seckill.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * 本地缓存管理器
 * 第二道防线：JVM本地内存标记，实现极致的 Fail-Fast
 */
@Slf4j
@Component
public class LocalCacheManager {
    
    @Value("${seckill.local-cache-expire-seconds:60}")
    private long localCacheExpireSeconds;
    
    /**
     * 售罄标记缓存
     * key: seckillId, value: true(已售罄)
     */
    private Cache<Long, Boolean> soldOutCache;
    
    /**
     * 库存缓存（用于快速判断）
     * key: seckillId, value: 库存数量
     */
    private Cache<Long, Integer> stockCache;
    
    /**
     * 用户购买标记缓存（防重复请求）
     * key: userId:seckillId, value: true(已购买)
     */
    private Cache<String, Boolean> userPurchasedCache;
    
    /**
     * 秒杀活动状态缓存
     * key: seckillId, value: true(进行中)
     */
    private Cache<Long, Boolean> seckillActiveCache;
    
    /**
     * 初始化本地缓存
     */
    @PostConstruct
    public void init() {
        soldOutCache = Caffeine.newBuilder()
                .expireAfterWrite(localCacheExpireSeconds, TimeUnit.SECONDS)
                .maximumSize(1000)
                .build();
        
        stockCache = Caffeine.newBuilder()
                .expireAfterWrite(localCacheExpireSeconds, TimeUnit.SECONDS)
                .maximumSize(1000)
                .build();
        
        userPurchasedCache = Caffeine.newBuilder()
                .expireAfterWrite(localCacheExpireSeconds, TimeUnit.SECONDS)
                .maximumSize(10000)
                .build();
        
        seckillActiveCache = Caffeine.newBuilder()
                .expireAfterWrite(localCacheExpireSeconds, TimeUnit.SECONDS)
                .maximumSize(1000)
                .build();
        
        log.info("✅ 本地缓存管理器初始化完成");
    }
    
    /**
     * 标记商品已售罄
     */
    public void markSoldOut(Long seckillId) {
        soldOutCache.put(seckillId, true);
        log.debug("🏷️ 标记商品已售罄 - seckillId: {}", seckillId);
    }
    
    /**
     * 检查商品是否已售罄（本地缓存）
     */
    public boolean isSoldOut(Long seckillId) {
        Boolean soldOut = soldOutCache.getIfPresent(seckillId);
        return Boolean.TRUE.equals(soldOut);
    }
    
    /**
     * 清除售罄标记（用于库存回滚）
     */
    public void clearSoldOut(Long seckillId) {
        soldOutCache.invalidate(seckillId);
        log.debug("🔄 清除售罄标记 - seckillId: {}", seckillId);
    }
    
    /**
     * 更新本地库存缓存
     */
    public void updateStock(Long seckillId, Integer stock) {
        stockCache.put(seckillId, stock);
        log.debug("📦 更新本地库存缓存 - seckillId: {}, stock: {}", seckillId, stock);
    }
    
    /**
     * 获取本地库存缓存
     */
    public Integer getStock(Long seckillId) {
        return stockCache.getIfPresent(seckillId);
    }
    
    /**
     * 标记用户已购买
     */
    public void markUserPurchased(Long userId, Long seckillId) {
        String key = buildUserPurchasedKey(userId, seckillId);
        userPurchasedCache.put(key, true);
        log.debug("👤 标记用户已购买 - userId: {}, seckillId: {}", userId, seckillId);
    }
    
    /**
     * 检查用户是否已购买（本地缓存）
     */
    public boolean isUserPurchased(Long userId, Long seckillId) {
        String key = buildUserPurchasedKey(userId, seckillId);
        Boolean purchased = userPurchasedCache.getIfPresent(key);
        return Boolean.TRUE.equals(purchased);
    }
    
    /**
     * 清除用户购买标记（用于订单取消）
     */
    public void clearUserPurchased(Long userId, Long seckillId) {
        String key = buildUserPurchasedKey(userId, seckillId);
        userPurchasedCache.invalidate(key);
        log.debug("🔄 清除用户购买标记 - userId: {}, seckillId: {}", userId, seckillId);
    }
    
    /**
     * 标记秒杀活动进行中
     */
    public void markSeckillActive(Long seckillId) {
        seckillActiveCache.put(seckillId, true);
        log.debug("⏰ 标记秒杀活动进行中 - seckillId: {}", seckillId);
    }
    
    /**
     * 检查秒杀活动是否进行中（本地缓存）
     */
    public boolean isSeckillActive(Long seckillId) {
        Boolean active = seckillActiveCache.getIfPresent(seckillId);
        return Boolean.TRUE.equals(active);
    }
    
    /**
     * 清除秒杀活动标记
     */
    public void clearSeckillActive(Long seckillId) {
        seckillActiveCache.invalidate(seckillId);
        log.debug("🔄 清除秒杀活动标记 - seckillId: {}", seckillId);
    }
    
    /**
     * 构建用户购买标记key
     */
    private String buildUserPurchasedKey(Long userId, Long seckillId) {
        return userId + ":" + seckillId;
    }
    
    /**
     * 批量预热本地缓存
     */
    public void preheatCache(Long seckillId, Integer stock, boolean isActive) {
        updateStock(seckillId, stock);
        
        if (isActive) {
            markSeckillActive(seckillId);
        }
        
        if (stock <= 0) {
            markSoldOut(seckillId);
        }
        
        log.info("🔥 预热本地缓存 - seckillId: {}, stock: {}, active: {}", 
                seckillId, stock, isActive);
    }
    
    /**
     * 清除所有缓存（用于测试或重置）
     */
    public void clearAll() {
        soldOutCache.invalidateAll();
        stockCache.invalidateAll();
        userPurchasedCache.invalidateAll();
        seckillActiveCache.invalidateAll();
        log.info("🧹 清除所有本地缓存");
    }
    
    /**
     * 获取缓存统计信息
     */
    public void printCacheStats() {
        log.info("📊 本地缓存统计:");
        log.info("  - 售罄标记缓存大小: {}", soldOutCache.estimatedSize());
        log.info("  - 库存缓存大小: {}", stockCache.estimatedSize());
        log.info("  - 用户购买标记缓存大小: {}", userPurchasedCache.estimatedSize());
        log.info("  - 活动状态缓存大小: {}", seckillActiveCache.estimatedSize());
    }
}