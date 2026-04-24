package com.booksphere.content.service.impl;

import com.booksphere.content.service.LikeService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 点赞服务实现
 * Redis 数据结构：
 * 1. Set: booksphere:post:likes:{postId} → 存储点赞用户ID集合（防重复）
 * 2. Hash: booksphere:post:like_count → 存储文章点赞总数（快速展示）
 */
@Slf4j
@Service
public class LikeServiceImpl implements LikeService {

    private static final String LIKE_SET_KEY_PREFIX = "booksphere:post:likes:";
    private static final String LIKE_COUNT_HASH_KEY = "booksphere:post:like_count";

    @Autowired
    private ReactiveRedisTemplate<String, Object> redisTemplate;

    @Override
    public Mono<Long> like(Long postId, Long userId) {
        String likeSetKey = LIKE_SET_KEY_PREFIX + postId;
        
        return redisTemplate.opsForSet().isMember(likeSetKey, userId.toString())
                .flatMap(isLiked -> {
                    if (Boolean.TRUE.equals(isLiked)) {
                        return getLikeCount(postId);
                    }
                    
                    return redisTemplate.opsForSet().add(likeSetKey, userId.toString())
                            .flatMap(added -> {
                                if (added > 0) {
                                    return redisTemplate.opsForHash()
                                            .increment(LIKE_COUNT_HASH_KEY, postId.toString(), 1L)
                                            .doOnNext(count -> 
                                                log.info("✅ 用户 {} 点赞文章 {}，当前总数: {}", userId, postId, count));
                                }
                                return Mono.just(0L);
                            });
                });
    }

    @Override
    public Mono<Long> unlike(Long postId, Long userId) {
        String likeSetKey = LIKE_SET_KEY_PREFIX + postId;
        
        return redisTemplate.opsForSet().isMember(likeSetKey, userId.toString())
                .flatMap(isLiked -> {
                    if (Boolean.FALSE.equals(isLiked)) {
                        return getLikeCount(postId);
                    }
                    
                    return redisTemplate.opsForSet().remove(likeSetKey, userId.toString())
                            .flatMap(removed -> {
                                if (removed > 0) {
                                    return redisTemplate.opsForHash()
                                            .increment(LIKE_COUNT_HASH_KEY, postId.toString(), -1L)
                                            .doOnNext(count -> 
                                                log.info("❌ 用户 {} 取消点赞文章 {}，当前总数: {}", userId, postId, count));
                                }
                                return Mono.just(0L);
                            });
                });
    }

    @Override
    public Mono<Long> getLikeCount(Long postId) {
        return redisTemplate.opsForHash()
                .get(LIKE_COUNT_HASH_KEY, postId.toString())
                .map(count -> {
                    if (count == null) return 0L;
                    if (count instanceof Number) {
                        return ((Number) count).longValue();
                    }
                    return Long.parseLong(count.toString());
                })
                .defaultIfEmpty(0L);
    }

    @Override
    public Mono<Boolean> isLiked(Long postId, Long userId) {
        String likeSetKey = LIKE_SET_KEY_PREFIX + postId;
        return redisTemplate.opsForSet()
                .isMember(likeSetKey, userId.toString())
                .defaultIfEmpty(false);
    }

    /**
     * 获取点赞用户集合（用于异步落盘）
     */
    public Mono<Set<String>> getLikedUsers(Long postId) {
        String likeSetKey = LIKE_SET_KEY_PREFIX + postId;
        // 🟢 修复：使用 Collectors.toSet() 替代错误的 HashSet::add
        return redisTemplate.opsForSet()
                .members(likeSetKey)
                .map(Object::toString)
                .collect(Collectors.toSet())
                .defaultIfEmpty(new HashSet<>());
    }
}