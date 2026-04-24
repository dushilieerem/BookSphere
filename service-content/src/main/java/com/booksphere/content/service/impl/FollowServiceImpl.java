package com.booksphere.content.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.booksphere.entity.Follow;
import com.booksphere.content.mapper.FollowMapper;
import com.booksphere.content.service.FollowService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Flux;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 关注服务实现
 * Redis 数据结构：
 * 1. ZSet: booksphere:following:{userId} → 我关注的人（score=关注时间戳）
 * 2. ZSet: booksphere:followers:{userId} → 我的粉丝（score=关注时间戳）
 */
@Slf4j
@Service
public class FollowServiceImpl implements FollowService {

    private static final String FOLLOWING_KEY_PREFIX = "booksphere:following:";
    private static final String FOLLOWERS_KEY_PREFIX = "booksphere:followers:";

    @Autowired
    private ReactiveRedisTemplate<String, Object> redisTemplate;

    @Autowired
    private FollowMapper followMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Mono<Boolean> follow(Long followerId, Long followeeId) {
        if (followerId.equals(followeeId)) {
            return Mono.just(false);
        }

        String followingKey = FOLLOWING_KEY_PREFIX + followerId;
        String followersKey = FOLLOWERS_KEY_PREFIX + followeeId;
        double timestamp = (double) Instant.now().toEpochMilli();

        // 1. 检查是否已关注
        return isFollowing(followerId, followeeId)
                .flatMap(isFollowing -> {
                    if (Boolean.TRUE.equals(isFollowing)) {
                        log.info("⚠️ 用户 {} 已关注用户 {}", followerId, followeeId);
                        return Mono.just(false);
                    }

                    // 2. 写入数据库（持久化）
                    Follow follow = new Follow();
                    follow.setFollowerId(followerId);
                    follow.setFollowingId(followeeId);
                    int rows = followMapper.insert(follow);  // insert 返回 int
                    
                    if (rows <= 0) {
                        log.error("❌ 关注关系写入数据库失败: {} -> {}", followerId, followeeId);
                        return Mono.just(false);
                    }

                    // 3. 写入 Redis ZSet（加速查询）
                    return redisTemplate.opsForZSet().add(followingKey, followeeId.toString(), timestamp)
                            .flatMap(followingAdded -> 
                                redisTemplate.opsForZSet().add(followersKey, followerId.toString(), timestamp)
                            )
                            .map(followersAdded -> {
                                log.info("✅ 用户 {} 关注用户 {} 成功", followerId, followeeId);
                                return true;
                            })
                            .onErrorResume(e -> {
                                log.error("❌ Redis 写入失败，但数据库已保存: {}", e.getMessage());
                                return Mono.just(true); // 数据库已保存，返回成功
                            });
                });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Mono<Boolean> unfollow(Long followerId, Long followeeId) {
        String followingKey = FOLLOWING_KEY_PREFIX + followerId;
        String followersKey = FOLLOWERS_KEY_PREFIX + followeeId;

        // 1. 检查是否已关注
        return isFollowing(followerId, followeeId)
                .flatMap(isFollowing -> {
                    if (Boolean.FALSE.equals(isFollowing)) {
                        log.info("⚠️ 用户 {} 未关注用户 {}", followerId, followeeId);
                        return Mono.just(false);
                    }

                    // 2. 从数据库删除
                    LambdaQueryWrapper<Follow> wrapper = new LambdaQueryWrapper<>();
                    wrapper.eq(Follow::getFollowerId, followerId)
                           .eq(Follow::getFollowingId, followeeId);
                    int rows = followMapper.delete(wrapper);
                    
                    if (rows <= 0) {
                        log.error("❌ 取消关注关系从数据库删除失败: {} -> {}", followerId, followeeId);
                        return Mono.just(false);
                    }

                    // 3. 从 Redis ZSet 删除
                    return redisTemplate.opsForZSet().remove(followingKey, followeeId.toString())
                            .flatMap(followingRemoved -> 
                                redisTemplate.opsForZSet().remove(followersKey, followerId.toString())
                            )
                            .map(followersRemoved -> {
                                log.info("✅ 用户 {} 取消关注用户 {} 成功", followerId, followeeId);
                                return true;
                            })
                            .onErrorResume(e -> {
                                log.error("❌ Redis 删除失败，但数据库已删除: {}", e.getMessage());
                                return Mono.just(true);
                            });
                });
    }

    @Override
    public Mono<Boolean> isFollowing(Long followerId, Long followeeId) {
        String followingKey = FOLLOWING_KEY_PREFIX + followerId;
        
        // 先查 Redis
        return redisTemplate.opsForZSet().score(followingKey, followeeId.toString())
                .map(score -> score != null)
                .defaultIfEmpty(false)
                .flatMap(existsInRedis -> {
                    if (existsInRedis) {
                        return Mono.just(true);
                    }
                    
                    // Redis 没有，查数据库
                    LambdaQueryWrapper<Follow> wrapper = new LambdaQueryWrapper<>();
                    wrapper.eq(Follow::getFollowerId, followerId)
                           .eq(Follow::getFollowingId, followeeId);
                    // 🟢 修复：selectCount 返回 Long，不能赋给 int
                    Long count = followMapper.selectCount(wrapper);
                    
                    // 如果数据库有但 Redis 没有，修复 Redis 数据
                    if (count != null && count > 0) {
                        double timestamp = (double) Instant.now().toEpochMilli();
                        String followersKey = FOLLOWERS_KEY_PREFIX + followeeId;
                        
                        // 异步写入缓存，不阻塞主流程
                        redisTemplate.opsForZSet().add(followingKey, followeeId.toString(), timestamp)
                                .flatMap(added -> 
                                    redisTemplate.opsForZSet().add(followersKey, followerId.toString(), timestamp)
                                ).subscribe();
                        
                        return Mono.just(true);
                    }
                    
                    return Mono.just(false);
                });
    }

    @Override
    public Mono<Set<String>> getFollowing(Long userId, int page, int size) {
        String followingKey = FOLLOWING_KEY_PREFIX + userId;
        long start = (long) (page - 1) * size;
        long end = start + size - 1;
        
        return redisTemplate.opsForZSet()
                .reverseRange(followingKey, Range.closed(start, end))
                .map(Object::toString)
                .collect(Collectors.toSet())
                .defaultIfEmpty(new HashSet<>());
    }

    @Override
    public Mono<Set<String>> getFollowers(Long userId, int page, int size) {
        String followersKey = FOLLOWERS_KEY_PREFIX + userId;
        long start = (long) (page - 1) * size;
        long end = start + size - 1;
        
        return redisTemplate.opsForZSet()
                .reverseRange(followersKey, Range.closed(start, end))
                .map(Object::toString)
                .collect(Collectors.toSet())
                .defaultIfEmpty(new HashSet<>());
    }

    @Override
    public Mono<Long> getFollowingCount(Long userId) {
        String followingKey = FOLLOWING_KEY_PREFIX + userId;
        return redisTemplate.opsForZSet().size(followingKey)
                .defaultIfEmpty(0L);
    }

    @Override
    public Mono<Long> getFollowersCount(Long userId) {
        String followersKey = FOLLOWERS_KEY_PREFIX + userId;
        return redisTemplate.opsForZSet().size(followersKey)
                .defaultIfEmpty(0L);
    }

    @Override
    public Mono<Set<String>> getCommonFollowing(Long userId1, Long userId2) {
        String followingKey1 = FOLLOWING_KEY_PREFIX + userId1;
        String followingKey2 = FOLLOWING_KEY_PREFIX + userId2;
        
        return redisTemplate.opsForZSet().intersect(followingKey1, followingKey2)
                .map(Object::toString)
                .collect(Collectors.toSet())
                .defaultIfEmpty(new HashSet<>());
    }
}