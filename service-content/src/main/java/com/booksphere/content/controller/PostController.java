package com.booksphere.content.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.booksphere.content.service.FeedService;
import com.booksphere.content.service.PostService;
import com.booksphere.content.vo.PostVO;
import com.booksphere.entity.Post;
import com.booksphere.result.Result;
import org.springframework.beans.BeanUtils;
import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/post")
public class PostController {

        @Autowired
    private PostService postService;

    @Autowired
    private FeedService feedService;

    /**
     * AI 辅助生成书评预览
     * @param bookTitle 书名
     * @param draft 用户感悟
     * @param style 文风
     */
    @GetMapping("/ai-preview")
    public Result<String> getAiPreview(
            @RequestParam("bookTitle") String bookTitle, // 已有名称，无需修改
            @RequestParam("draft") String draft,
            @RequestParam("style") String style) {
        try {
            String aiContent = postService.generateAiReview(bookTitle, draft, style);
            return Result.success(aiContent);
        } catch (Exception e) {
            return Result.error("AI 生成失败: " + e.getMessage());
        }
    }

    /**
     * 获取书评广场列表（分页）
     */
    @GetMapping("/list")
    public Result<List<PostVO>> listPosts(
            // 核心修复点：为 @RequestParam 添加显式的 value 名称
            @RequestParam(value = "page", defaultValue = "1") Integer page,
            @RequestParam(value = "size", defaultValue = "10") Integer size) {
        try {
            // 使用 MyBatis-Plus 进行分页查询
            List<Post> posts = postService.page(new Page<>(page, size)).getRecords();
            
            // 转换为 VO 实体
            List<PostVO> voList = posts.stream().map(p -> {
                PostVO vo = new PostVO();
                BeanUtils.copyProperties(p, vo);
                // 暂时 mock 一些用户信息
                vo.setUsername("书虫用户_" + p.getUserId()); 
                return vo;
            }).collect(Collectors.toList());
            
            return Result.success(voList);
        } catch (Exception e) {
            return Result.error("获取列表失败: " + e.getMessage());
        }
    }

        /**
     * 发布一条新的动态/书评（推模式）
     * 1. 写入 MySQL
     * 2. 异步推送到所有粉丝的 Feed 流收件箱
     */
    @PostMapping("/add")
    public Result<String> addPost(
            @RequestBody Post post,
            @RequestHeader("X-User-Id") Long userId) {
        try {
            // 使用网关透传的真实用户 ID
            post.setUserId(userId);
            
            // 初始化数据
            post.setLikeCount(0);
            post.setCommentCount(0);
            post.setIsAiAssisted(0); // 默认非AI辅助
            
            // 1. 保存到数据库
            postService.save(post);
            
            // 2. 异步推送到 Feed 流（推模式）
            long timestamp = Instant.now().toEpochMilli();
            feedService.publishToFeed(post.getId(), userId, timestamp)
                    .subscribe(success -> {
                        if (success) {
                            log.info("✅ 动态 {} 已推送到粉丝 Feed 流", post.getId());
                        } else {
                            log.warn("⚠️ 动态 {} 推送 Feed 流失败", post.getId());
                        }
                    });
            
            return Result.success("动态发布成功！");
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("发布失败: " + e.getMessage());
        }
    }
}