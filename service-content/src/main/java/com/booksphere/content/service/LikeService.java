package com.booksphere.content.service;

import reactor.core.publisher.Mono;

/**
 * 点赞服务接口
 * 采用 Redis 内存操作 + 异步落盘方案
 */
public interface LikeService {

    /**
     * 点赞
     * @param postId 文章ID
     * @param userId 用户ID
     * @return 点赞后的总点赞数
     */
    Mono<Long> like(Long postId, Long userId);

    /**
     * 取消点赞
     * @param postId 文章ID
     * @param userId 用户ID
     * @return 取消后的总点赞数
     */
    Mono<Long> unlike(Long postId, Long userId);

    /**
     * 获取文章点赞数
     * @param postId 文章ID
     * @return 点赞总数
     */
    Mono<Long> getLikeCount(Long postId);

    /**
     * 判断用户是否已点赞
     * @param postId 文章ID
     * @param userId 用户ID
     * @return true-已点赞，false-未点赞
     */
    Mono<Boolean> isLiked(Long postId, Long userId);
}
