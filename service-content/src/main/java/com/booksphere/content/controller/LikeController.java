package com.booksphere.content.controller;

import com.booksphere.content.service.LikeService;
import com.booksphere.result.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

/**
 * 点赞控制器
 * 所有点赞操作都在 Redis 中完成，毫秒级响应
 */
@Slf4j
@RestController
@RequestMapping("/post")
public class LikeController {

    @Autowired
    private LikeService likeService;

    /**
     * 点赞文章
     * POST /post/{postId}/like
     */
    @PostMapping("/{postId}/like")
    public Mono<Result<Long>> like(
            @PathVariable Long postId,
            @RequestHeader("X-User-Id") Long userId) {
        
        log.info("❤️ 用户 {} 点赞文章 {}", userId, postId);
        
        return likeService.like(postId, userId)
                .map(count -> {
                    log.info("✅ 点赞成功，当前总数: {}", count);
                    return Result.success(count);
                })
                .onErrorResume(e -> {
                    log.error("❌ 点赞失败: {}", e.getMessage());
                    return Mono.just(Result.error("点赞失败: " + e.getMessage()));
                });
    }

    /**
     * 取消点赞
     * DELETE /post/{postId}/like
     */
    @DeleteMapping("/{postId}/like")
    public Mono<Result<Long>> unlike(
            @PathVariable Long postId,
            @RequestHeader("X-User-Id") Long userId) {
        
        log.info("💔 用户 {} 取消点赞文章 {}", userId, postId);
        
        return likeService.unlike(postId, userId)
                .map(count -> {
                    log.info("✅ 取消点赞成功，当前总数: {}", count);
                    return Result.success(count);
                })
                .onErrorResume(e -> {
                    log.error("❌ 取消点赞失败: {}", e.getMessage());
                    return Mono.just(Result.error("取消点赞失败: " + e.getMessage()));
                });
    }

    /**
     * 获取文章点赞数
     * GET /post/{postId}/like/count
     */
    @GetMapping("/{postId}/like/count")
    public Mono<Result<Long>> getLikeCount(@PathVariable Long postId) {
        return likeService.getLikeCount(postId)
                .map(Result::success)
                .defaultIfEmpty(Result.success(0L));
    }

    /**
     * 检查用户是否已点赞
     * GET /post/{postId}/like/status
     */
    @GetMapping("/{postId}/like/status")
    public Mono<Result<Boolean>> isLiked(
            @PathVariable Long postId,
            @RequestHeader("X-User-Id") Long userId) {
        
        return likeService.isLiked(postId, userId)
                .map(Result::success)
                .defaultIfEmpty(Result.success(false));
    }
}
