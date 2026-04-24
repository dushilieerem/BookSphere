package com.booksphere.content.service;

import reactor.core.publisher.Mono;

import java.util.Set;

/**
 * 关注服务接口
 * 关系型数据库持久化 + Redis ZSet 加速
 */
public interface FollowService {

    /**
     * 关注用户
     * @param followerId 粉丝ID（当前用户）
     * @param followeeId 被关注者ID
     * @return 是否关注成功
     */
    Mono<Boolean> follow(Long followerId, Long followeeId);

    /**
     * 取消关注
     * @param followerId 粉丝ID（当前用户）
     * @param followeeId 被关注者ID
     * @return 是否取消成功
     */
    Mono<Boolean> unfollow(Long followerId, Long followeeId);

    /**
     * 检查是否已关注
     * @param followerId 粉丝ID
     * @param followeeId 被关注者ID
     * @return true-已关注，false-未关注
     */
    Mono<Boolean> isFollowing(Long followerId, Long followeeId);

    /**
     * 获取关注列表（我关注的人）
     * @param userId 用户ID
     * @param page 页码
     * @param size 每页大小
     * @return 关注用户ID列表
     */
    Mono<Set<String>> getFollowing(Long userId, int page, int size);

    /**
     * 获取粉丝列表（关注我的人）
     * @param userId 用户ID
     * @param page 页码
     * @param size 每页大小
     * @return 粉丝用户ID列表
     */
    Mono<Set<String>> getFollowers(Long userId, int page, int size);

    /**
     * 获取关注数
     * @param userId 用户ID
     * @return 关注人数
     */
    Mono<Long> getFollowingCount(Long userId);

    /**
     * 获取粉丝数
     * @param userId 用户ID
     * @return 粉丝数
     */
    Mono<Long> getFollowersCount(Long userId);

    /**
     * 获取共同关注
     * @param userId1 用户1
     * @param userId2 用户2
     * @return 共同关注的用户ID集合
     */
    Mono<Set<String>> getCommonFollowing(Long userId1, Long userId2);
}
