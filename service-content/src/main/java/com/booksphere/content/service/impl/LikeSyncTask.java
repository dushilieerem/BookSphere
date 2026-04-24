package com.booksphere.content.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.booksphere.entity.Post;
import com.booksphere.content.mapper.PostMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * 点赞数据异步落盘定时任务
 * 每5分钟执行一次，将 Redis 中的点赞数据同步到 MySQL
 * 实现最终一致性
 */
@Slf4j
@Component
public class LikeSyncTask {

    private static final String LIKE_COUNT_HASH_KEY = "booksphere:post:like_count";
    private static final String LIKE_SET_KEY_PREFIX = "booksphere:post:likes:";

    @Autowired
    private ReactiveRedisTemplate<String, Object> redisTemplate;

    @Autowired
    private PostMapper postMapper;

    @Autowired
    private LikeServiceImpl likeService;

    /**
     * 每5分钟执行一次同步
     */
    @Scheduled(fixedDelay = 5 * 60 * 1000) // 5分钟
    @Transactional(rollbackFor = Exception.class)
    public void syncLikeData() {
        log.info("🔄 开始同步点赞数据到 MySQL...");
        
        // 1. 获取所有文章的点赞总数
        syncLikeCounts();
        
        // 2. 获取每篇文章的点赞用户明细（可选，如果需要记录明细）
        // syncLikeDetails();
        
        log.info("✅ 点赞数据同步完成");
    }

    /**
     * 同步点赞总数到 t_post 表
     */
    private void syncLikeCounts() {
        // 获取 Redis 中所有文章的点赞数
        redisTemplate.opsForHash().entries(LIKE_COUNT_HASH_KEY)
                .collectMap(Map.Entry::getKey, Map.Entry::getValue)
                .subscribe(entries -> {
                    if (entries.isEmpty()) {
                        log.info("📭 Redis 中没有点赞数据需要同步");
                        return;
                    }

                    log.info("📊 发现 {} 篇文章有点赞数据需要同步", entries.size());
                    
                    // 批量更新到数据库
                    entries.forEach((postIdStr, countObj) -> {
                        try {
                            Long postId = Long.parseLong(postIdStr.toString());
                            Long count = parseCount(countObj);
                            
                            // 更新数据库
                            Post post = new Post();
                            post.setId(postId);
                            post.setLikeCount(count.intValue());
                            postMapper.updateById(post);
                            
                            log.debug("📝 更新文章 {} 点赞数: {}", postId, count);
                        } catch (Exception e) {
                            log.error("❌ 同步文章点赞数失败: postId={}, error={}", postIdStr, e.getMessage());
                        }
                    });
                });
    }

    /**
     * 同步点赞明细到 t_interaction 表（可选）
     * 如果需要记录谁在什么时候点赞了哪篇文章，可以启用此方法
     */
    private void syncLikeDetails() {
        // 获取所有有点赞数据的文章
        redisTemplate.keys(LIKE_SET_KEY_PREFIX + "*")
                .flatMap(key -> {
                    // 提取 postId
                    String postIdStr = key.substring(LIKE_SET_KEY_PREFIX.length());
                    Long postId = Long.parseLong(postIdStr);
                    
                    // 获取该文章的所有点赞用户
                    return likeService.getLikedUsers(postId)
                            .flatMap(userIds -> {
                                if (userIds.isEmpty()) {
                                    return Mono.empty();
                                }
                                
                                log.debug("📋 文章 {} 有 {} 个点赞用户需要同步", postId, userIds.size());
                                
                                // TODO: 这里可以批量插入到 t_interaction 表
                                // 注意：需要处理去重和更新逻辑
                                
                                return Mono.empty();
                            });
                })
                .subscribe();
    }

    private Long parseCount(Object countObj) {
        if (countObj == null) {
            return 0L;
        }
        if (countObj instanceof Integer) {
            return ((Integer) countObj).longValue();
        }
        if (countObj instanceof Long) {
            return (Long) countObj;
        }
        if (countObj instanceof String) {
            return Long.parseLong((String) countObj);
        }
        return Long.parseLong(countObj.toString());
    }
}
