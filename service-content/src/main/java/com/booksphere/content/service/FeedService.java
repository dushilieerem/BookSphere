package com.booksphere.content.service;

import reactor.core.publisher.Mono;

import java.util.List;

/**
 * Feed 流服务接口
 * 推模式（写扩散）：用户发布动态时，推送到所有粉丝的收件箱
 */
public interface FeedService {

    /**
     * 发布动态（推模式）
     * 1. 写入 MySQL
     * 2. 异步推送到所有粉丝的 Redis 收件箱
     * @param postId 动态ID
     * @param authorId 作者ID
     * @param timestamp 发布时间戳
     * @return 是否推送成功
     */
    Mono<Boolean> publishToFeed(Long postId, Long authorId, Long timestamp);

    /**
     * 获取 Feed 流（游标分页）
     * @param userId 用户ID（查看者）
     * @param maxTimestamp 最大时间戳（游标，第一次传0或null）
     * @param size 每页大小
     * @return 动态ID列表（按时间倒序）
     */
    Mono<List<String>> getFeed(Long userId, Long maxTimestamp, int size);

    /**
     * 获取 Feed 流总数
     * @param userId 用户ID
     * @return Feed 流中的动态总数
     */
    Mono<Long> getFeedCount(Long userId);
    Mono<Long> cleanupOldFeeds(Long userId, Long expireDays);

    /**
     * 删除动态（从所有粉丝的收件箱中移除）
     * @param postId 动态ID
     * @param authorId 作者ID
     * @return 是否删除成功
     */
    Mono<Boolean> removeFromFeed(Long postId, Long authorId);
}
