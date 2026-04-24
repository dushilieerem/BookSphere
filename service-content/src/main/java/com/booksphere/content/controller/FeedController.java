package com.booksphere.content.controller;

import com.booksphere.content.service.FeedService;
import com.booksphere.result.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * Feed 流控制器
 * 企业级游标分页，解决传统分页的重复数据问题
 */
@Slf4j
@RestController
@RequestMapping("/feed")
public class FeedController {

    @Autowired
    private FeedService feedService;

    /**
     * 获取 Feed 流（游标分页）
     * GET /feed?maxTimestamp=0&size=20
     */
    @GetMapping
    public Mono<Result<List<String>>> getFeed(
            @RequestHeader("X-User-Id") Long userId,
            // 🟢 修复1：显式指定参数名，防止 Spring Boot 3.2+ 报错
            @RequestParam(value = "maxTimestamp", required = false) Long maxTimestamp,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        
        log.info("📰 用户 {} 获取 Feed 流，游标: {}, 大小: {}", userId, maxTimestamp, size);
        
        return feedService.getFeed(userId, maxTimestamp, size)
                .map(postIds -> {
                    log.info("✅ 获取到 {} 条动态", postIds.size());
                    return Result.success(postIds);
                })
                .defaultIfEmpty(Result.success(List.of()))
                .onErrorResume(e -> {
                    log.error("❌ 获取 Feed 流失败: {}", e.getMessage());
                    // 🟢 修复2：显式指定泛型 <List<String>> 解决 Type mismatch
                    return Mono.just(Result.<List<String>>error("获取动态失败: " + e.getMessage()));
                });
    }

    /**
     * 获取 Feed 流总数
     * GET /feed/count
     */
    @GetMapping("/count")
    public Mono<Result<Long>> getFeedCount(@RequestHeader("X-User-Id") Long userId) {
        return feedService.getFeedCount(userId)
                .map(Result::success)
                .defaultIfEmpty(Result.success(0L));
    }

    /**
     * 删除动态（从 Feed 流中移除）
     * DELETE /feed/{postId}
     * 注意：只有作者可以删除自己的动态
     */
    @DeleteMapping("/{postId}")
    public Mono<Result<Boolean>> removeFromFeed(
            // 🟢 修复1：显式指定 PathVariable 的参数名
            @PathVariable(value = "postId") Long postId,
            @RequestHeader("X-User-Id") Long userId) {
        
        log.info("🗑️ 用户 {} 从 Feed 流中删除动态 {}", userId, postId);
        
        // TODO: 需要验证用户是否有权限删除（需要查询动态的作者）
        // 这里简化处理，假设用户就是作者
        
        return feedService.removeFromFeed(postId, userId)
                .map(success -> {
                    if (Boolean.TRUE.equals(success)) {
                        return Result.success(true);
                    } else {
                        // 🟢 修复2：显式指定泛型 <Boolean>
                        return Result.<Boolean>error("删除动态失败");
                    }
                })
                .onErrorResume(e -> {
                    log.error("❌ 删除动态失败: {}", e.getMessage());
                    // 🟢 修复2：显式指定泛型 <Boolean>
                    return Mono.just(Result.<Boolean>error("删除失败: " + e.getMessage()));
                });
    }
}