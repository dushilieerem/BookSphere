package com.booksphere.content.service.impl;

import com.booksphere.content.service.FeedService;
import com.booksphere.content.service.FollowService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.Limit;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Feed 流服务实现（推模式）
 * Redis 数据结构：
 * ZSet: booksphere:feed:inbox:{userId} → 用户的收件箱（score=发布时间戳，member=postId）
 */
@Slf4j
@Service
public class FeedServiceImpl implements FeedService {

    private static final String FEED_INBOX_KEY_PREFIX = "booksphere:feed:inbox:";

    @Autowired
    private ReactiveRedisTemplate<String, Object> redisTemplate;

    @Autowired
    private FollowService followService;

    @Override
    public Mono<Boolean> publishToFeed(Long postId, Long authorId, Long timestamp) {
        log.info("📤 发布动态到 Feed 流 - postId: {}, authorId: {}, timestamp: {}", 
                postId, authorId, timestamp);
        // 1. 先写入 MySQL（由 PostController 完成）
        // 2. 异步推送到粉丝收件箱
        pushToFollowersInbox(postId, authorId, timestamp);
        return Mono.just(true);
    }

    /**
     * 异步推送到所有粉丝的收件箱
     */
    @Async
    public void pushToFollowersInbox(Long postId, Long authorId, Long timestamp) {
        log.info("🚀 开始异步推送动态 {} 到粉丝收件箱", postId);
        
        AtomicInteger page = new AtomicInteger(1);
        int size = 100;
        AtomicBoolean hasMore = new AtomicBoolean(true);
        
        while (hasMore.get()) {
            try {
                double score = (double) timestamp;

                followService.getFollowers(authorId, page.get(), size)
                        .flatMapMany(Flux::fromIterable)
                        .flatMap(followerId -> {
                            String inboxKey = FEED_INBOX_KEY_PREFIX + followerId;
                            return redisTemplate.opsForZSet()
                                    .add(inboxKey, Objects.requireNonNull(postId.toString()), score)
                                    .doOnNext(added -> {
                                        if (added) {
                                            log.debug("📨 推送动态 {} 到用户 {} 的收件箱", postId, followerId);
                                        }
                                    });
                        })
                        .collectList()
                        .block(); // 在 @Async 方法中可以使用 block
                
                // 检查是否还有更多粉丝
                followService.getFollowersCount(authorId)
                        .flatMap(total -> {
                            long processed = (long) page.get() * size;
                            if (processed >= total) {
                                hasMore.set(false);
                                log.info("✅ 动态 {} 已推送到所有 {} 个粉丝的收件箱", postId, total);
                            } else {
                                page.incrementAndGet();
                                log.debug("📄 继续处理下一页粉丝，已处理: {}", processed);
                            }
                            return Mono.empty();
                        })
                        .block();
                        
            } catch (Exception e) {
                log.error("❌ 推送动态到粉丝收件箱失败: {}", e.getMessage());
                hasMore.set(false);
            }
        }
    }

    @Override
    public Mono<List<String>> getFeed(Long userId, Long maxTimestamp, int size) {
        String inboxKey = FEED_INBOX_KEY_PREFIX + userId;
        
        if (maxTimestamp == null || maxTimestamp <= 0) {
            // 第一次请求，获取最新的 size 条
            return redisTemplate.opsForZSet()
                    .reverseRange(inboxKey, Range.closed(0L, (long) size - 1))
                    .map(Object::toString)
                    .collectList()
                    .defaultIfEmpty(new ArrayList<>());
        } else {
            Range<Double> range = Range.leftUnbounded(Range.Bound.inclusive((double) maxTimestamp - 1));
            Limit limit = Limit.limit().count(size);
            
            return redisTemplate.opsForZSet()
                    .reverseRangeByScore(inboxKey, range, limit)
                    .map(Object::toString)
                    .collectList()
                    .defaultIfEmpty(new ArrayList<>());
        }
    }

    @Override
    public Mono<Long> getFeedCount(Long userId) {
        String inboxKey = FEED_INBOX_KEY_PREFIX + userId;
        return redisTemplate.opsForZSet().size(inboxKey)
                .defaultIfEmpty(0L);
    }

    @Override
    public Mono<Boolean> removeFromFeed(Long postId, Long authorId) {
        log.info("🗑️ 从 Feed 流中删除动态 - postId: {}, authorId: {}", postId, authorId);
        
        return followService.getFollowersCount(authorId)
                .flatMap(total -> {
                    if (total == 0) {
                        return Mono.just(true);
                    }
                    
                    AtomicInteger page = new AtomicInteger(1);
                    int size = 100;
                    AtomicBoolean hasMore = new AtomicBoolean(true);
                    
                    return Flux.<Boolean>create(sink -> {
                        while (hasMore.get()) {
                            try {
                                followService.getFollowers(authorId, page.get(), size)
                                        .flatMapMany(Flux::fromIterable)
                                        .flatMap(followerId -> {
                                            String inboxKey = FEED_INBOX_KEY_PREFIX + followerId;
                                            return redisTemplate.opsForZSet().remove(inboxKey, postId.toString());
                                        })
                                        .collectList()
                                        .block();
                                        
                                long processed = (long) page.get() * size;
                                if (processed >= total) {
                                    hasMore.set(false);
                                } else {
                                    page.incrementAndGet();
                                }
                            } catch (Exception e) {
                                log.error("❌ 从粉丝收件箱删除动态失败: {}", e.getMessage());
                                hasMore.set(false);
                                sink.error(e);
                                return;
                            }
                        }
                        sink.next(true);
                        sink.complete();
                    }).single();
                })
                .onErrorResume(e -> {
                    log.error("❌ 删除动态失败: {}", e.getMessage());
                    return Mono.just(false);
                });
    }

    @Override
    public Mono<Long> cleanupOldFeeds(Long userId, Long expireDays) {
        String inboxKey = FEED_INBOX_KEY_PREFIX + userId;
        long expireTime = Instant.now().minusSeconds(expireDays * 24 * 60 * 60).toEpochMilli();
        
        Range<Double> range = Range.rightUnbounded(Range.Bound.inclusive((double) expireTime));
        return redisTemplate.opsForZSet()
                .removeRangeByScore(inboxKey, range)
                .doOnNext(removed -> {
                    if (removed > 0) {
                        log.info("🧹 清理用户 {} 的 {} 条过期动态", userId, removed);
                    }
                });
    }
}