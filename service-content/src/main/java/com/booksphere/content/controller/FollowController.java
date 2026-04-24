package com.booksphere.content.controller;

import com.booksphere.content.service.FollowService;
import com.booksphere.result.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.Set;

/**
 * 关注控制器
 */
@Slf4j
@RestController
@RequestMapping("/user")
public class FollowController {

    @Autowired
    private FollowService followService;

    /**
     * 关注用户
     * POST /user/{followeeId}/follow
     */
    @PostMapping("/{followeeId}/follow")
    public Mono<Result<Boolean>> follow(
            // 🟢 修复1: 显式指定 PathVariable 名称
            @PathVariable("followeeId") Long followeeId,
            @RequestHeader("X-User-Id") Long followerId) {
        
        log.info("👥 用户 {} 关注用户 {}", followerId, followeeId);
        
        return followService.follow(followerId, followeeId)
                .map(success -> {
                    if (Boolean.TRUE.equals(success)) { // 推荐做法，防止 NPE
                        return Result.success(true);
                    } else {
                        // 🟢 修复2: 显式指定泛型 <Boolean>
                        return Result.<Boolean>error("关注失败，可能已关注或不能关注自己");
                    }
                })
                .onErrorResume(e -> {
                    log.error("❌ 关注失败: {}", e.getMessage());
                    // 🟢 修复2: 显式指定泛型 <Boolean>
                    return Mono.just(Result.<Boolean>error("关注失败: " + e.getMessage()));
                });
    }

    /**
     * 取消关注
     * DELETE /user/{followeeId}/follow
     */
    @DeleteMapping("/{followeeId}/follow")
    public Mono<Result<Boolean>> unfollow(
            // 🟢 修复1: 显式指定 PathVariable 名称
            @PathVariable("followeeId") Long followeeId,
            @RequestHeader("X-User-Id") Long followerId) {
        
        log.info("👥 用户 {} 取消关注用户 {}", followerId, followeeId);
        
        return followService.unfollow(followerId, followeeId)
                .map(success -> {
                    if (Boolean.TRUE.equals(success)) {
                        return Result.success(true);
                    } else {
                        // 🟢 修复2: 显式指定泛型 <Boolean>
                        return Result.<Boolean>error("取消关注失败，可能未关注");
                    }
                })
                .onErrorResume(e -> {
                    log.error("❌ 取消关注失败: {}", e.getMessage());
                    // 🟢 修复2: 显式指定泛型 <Boolean>
                    return Mono.just(Result.<Boolean>error("取消关注失败: " + e.getMessage()));
                });
    }

    /**
     * 检查是否已关注
     * GET /user/{followeeId}/follow/status
     */
    @GetMapping("/{followeeId}/follow/status")
    public Mono<Result<Boolean>> isFollowing(
            // 🟢 修复1: 显式指定 PathVariable 名称
            @PathVariable("followeeId") Long followeeId,
            @RequestHeader("X-User-Id") Long followerId) {
        
        return followService.isFollowing(followerId, followeeId)
                .map(Result::success)
                .defaultIfEmpty(Result.success(false));
    }

    /**
     * 获取关注列表
     * GET /user/following?page=1&size=20
     */
    @GetMapping("/following")
    public Mono<Result<Set<String>>> getFollowing(
            @RequestHeader("X-User-Id") Long userId,
            // 🟢 修复1: 显式指定 RequestParam 名称
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        
        return followService.getFollowing(userId, page, size)
                .map(Result::success)
                .defaultIfEmpty(Result.success(Set.of()));
    }

    /**
     * 获取粉丝列表
     * GET /user/followers?page=1&size=20
     */
    @GetMapping("/followers")
    public Mono<Result<Set<String>>> getFollowers(
            @RequestHeader("X-User-Id") Long userId,
            // 🟢 修复1: 显式指定 RequestParam 名称
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        
        return followService.getFollowers(userId, page, size)
                .map(Result::success)
                .defaultIfEmpty(Result.success(Set.of()));
    }

    /**
     * 获取关注数
     * GET /user/following/count
     */
    @GetMapping("/following/count")
    public Mono<Result<Long>> getFollowingCount(@RequestHeader("X-User-Id") Long userId) {
        return followService.getFollowingCount(userId)
                .map(Result::success)
                .defaultIfEmpty(Result.success(0L));
    }

    /**
     * 获取粉丝数
     * GET /user/followers/count
     */
    @GetMapping("/followers/count")
    public Mono<Result<Long>> getFollowersCount(@RequestHeader("X-User-Id") Long userId) {
        return followService.getFollowersCount(userId)
                .map(Result::success)
                .defaultIfEmpty(Result.success(0L));
    }

    /**
     * 获取共同关注
     * GET /user/{userId}/common-following
     */
    @GetMapping("/{userId}/common-following")
    public Mono<Result<Set<String>>> getCommonFollowing(
            // 🟢 修复1: 显式指定 PathVariable 名称
            @PathVariable("userId") Long userId,
            @RequestHeader("X-User-Id") Long currentUserId) {
        
        return followService.getCommonFollowing(currentUserId, userId)
                .map(Result::success)
                .defaultIfEmpty(Result.success(Set.of()));
    }
}