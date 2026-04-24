package com.booksphere.seckill.service;

import com.booksphere.seckill.cache.LocalCacheManager;
import com.booksphere.seckill.entity.SeckillBook;
import com.booksphere.seckill.mapper.SeckillBookMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 秒杀服务
 * 负责秒杀活动的管理、预热、状态维护
 */
@Slf4j
@Service
public class SeckillService {
    
    @Value("${seckill.preheat-minutes:5}")
    private int preheatMinutes;
    
    @Autowired
    private SeckillBookMapper seckillBookMapper;
    
    @Autowired
    private RedisSeckillService redisSeckillService;
    
    @Autowired
    private LocalCacheManager localCacheManager;
    
    /**
     * 初始化秒杀服务
     */
    @PostConstruct
    public void init() {
        log.info("🚀 秒杀服务初始化...");
        
        // 预热即将开始的秒杀活动
        preheatUpcomingSeckills();
        
        log.info("✅ 秒杀服务初始化完成");
    }
    
    /**
     * 预热即将开始的秒杀活动
     */
    @Scheduled(fixedDelay = 60000) // 每分钟执行一次
    public void preheatUpcomingSeckills() {
        try {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime preheatTime = now.plusMinutes(preheatMinutes);
            
            // 查询即将开始的秒杀活动
            List<SeckillBook> upcomingSeckills = seckillBookMapper.selectUpcomingSeckills(
                    now, preheatTime);
            
            for (SeckillBook seckill : upcomingSeckills) {
                // 预热Redis库存
                redisSeckillService.preheatStock(seckill.getId(), seckill.getStock());
                
                // 预热本地缓存
                localCacheManager.preheatCache(
                        seckill.getId(), 
                        seckill.getStock(), 
                        seckill.isActive()
                );
                
                log.info("🔥 预热秒杀活动 - id: {}, title: {}, stock: {}", 
                        seckill.getId(), seckill.getTitle(), seckill.getStock());
            }
            
        } catch (Exception e) {
            log.error("❌ 预热秒杀活动失败: {}", e.getMessage(), e);
        }
    }
    
    /**
     * 更新秒杀活动状态
     */
    @Scheduled(fixedDelay = 30000) // 每30秒执行一次
    public void updateSeckillStatus() {
        try {
            LocalDateTime now = LocalDateTime.now();
            
            // 更新进行中的秒杀活动
            List<SeckillBook> activeSeckills = seckillBookMapper.selectActiveSeckills(now);
            for (SeckillBook seckill : activeSeckills) {
                if (seckill.getStatus() != 1) {
                    seckill.setStatus(1); // 进行中
                    seckillBookMapper.updateById(seckill);
                    log.info("🔄 更新秒杀活动状态为进行中 - id: {}", seckill.getId());
                    
                    // 更新本地缓存
                    localCacheManager.markSeckillActive(seckill.getId());
                }
            }
            
            // 更新已结束的秒杀活动
            List<SeckillBook> endedSeckills = seckillBookMapper.selectEndedSeckills(now);
            for (SeckillBook seckill : endedSeckills) {
                if (seckill.getStatus() != 2) {
                    seckill.setStatus(2); // 已结束
                    seckillBookMapper.updateById(seckill);
                    log.info("🔄 更新秒杀活动状态为已结束 - id: {}", seckill.getId());
                    
                    // 清理本地缓存
                    localCacheManager.clearSeckillActive(seckill.getId());
                }
            }
            
        } catch (Exception e) {
            log.error("❌ 更新秒杀活动状态失败: {}", e.getMessage(), e);
        }
    }
    
    /**
     * 检查秒杀活动是否进行中
     */
    public boolean isSeckillActive(Long seckillId) {
        try {
            // 先检查本地缓存
            if (localCacheManager.isSeckillActive(seckillId)) {
                return true;
            }
            
            // 查询数据库
            SeckillBook seckill = seckillBookMapper.selectById(seckillId);
            if (seckill == null) {
                return false;
            }
            
            boolean isActive = seckill.isActive();
            
            // 更新本地缓存
            if (isActive) {
                localCacheManager.markSeckillActive(seckillId);
            }
            
            return isActive;
            
        } catch (Exception e) {
            log.error("❌ 检查秒杀活动状态失败 - seckillId: {}, error: {}", seckillId, e.getMessage());
            return false;
        }
    }
    
    /**
     * 获取进行中的秒杀活动列表
     */
    public List<SeckillBook> getActiveSeckills() {
        try {
            LocalDateTime now = LocalDateTime.now();
            return seckillBookMapper.selectActiveSeckills(now);
        } catch (Exception e) {
            log.error("❌ 获取进行中秒杀活动失败: {}", e.getMessage(), e);
            return List.of();
        }
    }
    
    /**
     * 获取秒杀活动详情
     */
    public SeckillBook getSeckillDetail(Long seckillId) {
        try {
            SeckillBook seckill = seckillBookMapper.selectById(seckillId);
            
            if (seckill != null) {
                // 获取Redis中的实时库存
                Integer redisStock = redisSeckillService.getStock(seckillId);
                if (redisStock != null) {
                    // 使用Redis库存（更准确）
                    seckill.setStock(redisStock);
                }
            }
            
            return seckill;
            
        } catch (Exception e) {
            log.error("❌ 获取秒杀详情失败 - seckillId: {}, error: {}", seckillId, e.getMessage(), e);
            return null;
        }
    }
    
    /**
     * 创建秒杀活动
     */
    public boolean createSeckill(SeckillBook seckill) {
        try {
            // 验证时间
            if (seckill.getStartTime().isAfter(seckill.getEndTime())) {
                log.error("❌ 秒杀开始时间不能晚于结束时间");
                return false;
            }
            
            // 验证库存
            if (seckill.getStock() <= 0) {
                log.error("❌ 秒杀库存必须大于0");
                return false;
            }
            
            // 插入数据库
            int result = seckillBookMapper.insert(seckill);
            
            if (result > 0) {
                log.info("✅ 创建秒杀活动成功 - id: {}, title: {}", seckill.getId(), seckill.getTitle());
                return true;
            } else {
                log.error("❌ 创建秒杀活动失败 - title: {}", seckill.getTitle());
                return false;
            }
            
        } catch (Exception e) {
            log.error("❌ 创建秒杀活动异常: {}", e.getMessage(), e);
            return false;
        }
    }
    
    /**
     * 更新秒杀活动
     */
    public boolean updateSeckill(SeckillBook seckill) {
        try {
            // 验证活动是否已开始
            SeckillBook existing = seckillBookMapper.selectById(seckill.getId());
            if (existing == null) {
                log.error("❌ 秒杀活动不存在 - id: {}", seckill.getId());
                return false;
            }
            
            if (existing.isStarted()) {
                log.error("❌ 秒杀活动已开始，不能修改 - id: {}", seckill.getId());
                return false;
            }
            
            // 更新数据库
            int result = seckillBookMapper.updateById(seckill);
            
            if (result > 0) {
                log.info("✅ 更新秒杀活动成功 - id: {}", seckill.getId());
                return true;
            } else {
                log.error("❌ 更新秒杀活动失败 - id: {}", seckill.getId());
                return false;
            }
            
        } catch (Exception e) {
            log.error("❌ 更新秒杀活动异常: {}", e.getMessage(), e);
            return false;
        }
    }
    
    /**
     * 删除秒杀活动
     */
    public boolean deleteSeckill(Long seckillId) {
        try {
            // 验证活动是否已开始
            SeckillBook existing = seckillBookMapper.selectById(seckillId);
            if (existing == null) {
                log.error("❌ 秒杀活动不存在 - id: {}", seckillId);
                return false;
            }
            
            if (existing.isStarted()) {
                log.error("❌ 秒杀活动已开始，不能删除 - id: {}", seckillId);
                return false;
            }
            
            // 删除数据库记录
            int result = seckillBookMapper.deleteById(seckillId);
            
            if (result > 0) {
                log.info("✅ 删除秒杀活动成功 - id: {}", seckillId);
                return true;
            } else {
                log.error("❌ 删除秒杀活动失败 - id: {}", seckillId);
                return false;
            }
            
        } catch (Exception e) {
            log.error("❌ 删除秒杀活动异常: {}", e.getMessage(), e);
            return false;
        }
    }
    
    /**
     * 获取秒杀统计数据
     */
    public SeckillStats getSeckillStats(Long seckillId) {
        try {
            SeckillBook seckill = seckillBookMapper.selectById(seckillId);
            if (seckill == null) {
                return null;
            }
            
            SeckillStats stats = new SeckillStats();
            stats.setSeckillId(seckillId);
            stats.setTotalStock(seckill.getStock() + seckill.getSold());
            stats.setSold(seckill.getSold());
            
            // 获取Redis实时库存
            Integer redisStock = redisSeckillService.getStock(seckillId);
            if (redisStock != null) {
                stats.setRemainingStock(redisStock);
            } else {
                stats.setRemainingStock(seckill.getStock());
            }
            
            // 计算售罄率
            if (stats.getTotalStock() > 0) {
                double soldRate = (double) stats.getSold() / stats.getTotalStock() * 100;
                stats.setSoldRate(Math.round(soldRate * 100) / 100.0);
            }
            
            return stats;
            
        } catch (Exception e) {
            log.error("❌ 获取秒杀统计数据失败 - seckillId: {}, error: {}", seckillId, e.getMessage());
            return null;
        }
    }
    
    /**
     * 秒杀统计数据类
     */
    public static class SeckillStats {
        private Long seckillId;
        private Integer totalStock;
        private Integer sold;
        private Integer remainingStock;
        private Double soldRate; // 售罄率（百分比）
        
        // Getters and Setters
        public Long getSeckillId() { return seckillId; }
        public void setSeckillId(Long seckillId) { this.seckillId = seckillId; }
        
        public Integer getTotalStock() { return totalStock; }
        public void setTotalStock(Integer totalStock) { this.totalStock = totalStock; }
        
        public Integer getSold() { return sold; }
        public void setSold(Integer sold) { this.sold = sold; }
        
        public Integer getRemainingStock() { return remainingStock; }
        public void setRemainingStock(Integer remainingStock) { this.remainingStock = remainingStock; }
        
        public Double getSoldRate() { return soldRate; }
        public void setSoldRate(Double soldRate) { this.soldRate = soldRate; }
    }
}