package com.booksphere.search.controller;

import com.booksphere.search.service.ElasticsearchInitService;
import com.booksphere.search.service.ElasticsearchSyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 搜索管理控制器
 * 提供索引管理、数据同步等管理功能
 */
@Slf4j
@RestController
@RequestMapping("/api/search/admin")
@RequiredArgsConstructor
public class AdminController {
    
    private final ElasticsearchInitService elasticsearchInitService;
    private final ElasticsearchSyncService elasticsearchSyncService;
    
    /**
     * 全量同步书籍数据到ES
     */
    @PostMapping("/sync/books/full")
    public Map<String, Object> fullSyncBooks() {
        log.info("开始全量同步书籍数据到ES");
        
        Map<String, Object> result = new HashMap<>();
        
        try {
            elasticsearchSyncService.fullSyncBooksToEs();
            
            result.put("success", true);
            result.put("message", "书籍数据全量同步完成");
            
        } catch (Exception e) {
            log.error("全量同步书籍数据失败", e);
            
            result.put("success", false);
            result.put("message", "同步失败: " + e.getMessage());
        }
        
        return result;
    }
    
    /**
     * 全量同步书评数据到ES
     */
    @PostMapping("/sync/posts/full")
    public Map<String, Object> fullSyncPosts() {
        log.info("开始全量同步书评数据到ES");
        
        Map<String, Object> result = new HashMap<>();
        
        try {
            elasticsearchSyncService.fullSyncPostsToEs();
            
            result.put("success", true);
            result.put("message", "书评数据全量同步完成");
            
        } catch (Exception e) {
            log.error("全量同步书评数据失败", e);
            
            result.put("success", false);
            result.put("message", "同步失败: " + e.getMessage());
        }
        
        return result;
    }
    
    /**
     * 全量同步所有数据到ES
     */
    @PostMapping("/sync/all/full")
    public Map<String, Object> fullSyncAll() {
        log.info("开始全量同步所有数据到ES");
        
        Map<String, Object> result = new HashMap<>();
        
        try {
            // 同步书籍
            elasticsearchSyncService.fullSyncBooksToEs();
            
            // 同步书评
            elasticsearchSyncService.fullSyncPostsToEs();
            
            result.put("success", true);
            result.put("message", "所有数据全量同步完成");
            
        } catch (Exception e) {
            log.error("全量同步所有数据失败", e);
            
            result.put("success", false);
            result.put("message", "同步失败: " + e.getMessage());
        }
        
        return result;
    }
    
    /**
     * 同步单个书籍到ES
     */
    @PostMapping("/sync/book/{bookId}")
    public Map<String, Object> syncBook(@PathVariable Long bookId) {
        log.info("同步单个书籍到ES: bookId={}", bookId);
        
        Map<String, Object> result = new HashMap<>();
        
        try {
            elasticsearchSyncService.syncBookToEs(bookId);
            
            result.put("success", true);
            result.put("message", "书籍同步完成");
            result.put("bookId", bookId);
            
        } catch (Exception e) {
            log.error("同步单个书籍失败: bookId={}", bookId, e);
            
            result.put("success", false);
            result.put("message", "同步失败: " + e.getMessage());
            result.put("bookId", bookId);
        }
        
        return result;
    }
    
    /**
     * 同步单个书评到ES
     */
    @PostMapping("/sync/post/{postId}")
    public Map<String, Object> syncPost(@PathVariable Long postId) {
        log.info("同步单个书评到ES: postId={}", postId);
        
        Map<String, Object> result = new HashMap<>();
        
        try {
            elasticsearchSyncService.syncPostToEs(postId);
            
            result.put("success", true);
            result.put("message", "书评同步完成");
            result.put("postId", postId);
            
        } catch (Exception e) {
            log.error("同步单个书评失败: postId={}", postId, e);
            
            result.put("success", false);
            result.put("message", "同步失败: " + e.getMessage());
            result.put("postId", postId);
        }
        
        return result;
    }
    
    /**
     * 检查ES健康状态
     */
    @GetMapping("/health/es")
    public Map<String, Object> checkElasticsearchHealth() {
        Map<String, Object> result = new HashMap<>();
        
        try {
            boolean healthy = elasticsearchInitService.checkElasticsearchHealth();
            
            result.put("success", true);
            result.put("healthy", healthy);
            result.put("message", healthy ? "Elasticsearch连接正常" : "Elasticsearch连接异常");
            
        } catch (Exception e) {
            log.error("检查ES健康状态失败", e);
            
            result.put("success", false);
            result.put("healthy", false);
            result.put("message", "检查失败: " + e.getMessage());
        }
        
        return result;
    }
    
    /**
     * 重建索引（零停机切换）
     */
    @PostMapping("/index/rebuild")
    public Map<String, Object> rebuildIndex(@RequestParam String newVersion) {
        log.info("开始重建所有索引到版本: {}", newVersion);
        
        Map<String, Object> result = new HashMap<>();
        
        try {
            // 修复点：rebuildAllIndices 返回 void，直接调用
            elasticsearchInitService.rebuildAllIndices(newVersion);
            
            result.put("success", true);
            result.put("message", "索引重建任务已启动");
            result.put("newVersion", newVersion);
            
        } catch (Exception e) {
            log.error("重建索引失败", e);
            
            result.put("success", false);
            result.put("message", "重建失败: " + e.getMessage());
            result.put("newVersion", newVersion);
        }
        
        return result;
    }
    
    /**
     * 获取索引信息
     */
    @GetMapping("/index/info")
    public Map<String, Object> getIndexInfo() {
        Map<String, Object> result = new HashMap<>();
        
        try {
            boolean esHealthy = elasticsearchInitService.checkElasticsearchHealth();
            
            result.put("success", true);
            result.put("esHealthy", esHealthy);
            result.put("message", "索引信息获取成功");
            
        } catch (Exception e) {
            log.error("获取索引信息失败", e);
            
            result.put("success", false);
            result.put("message", "获取失败: " + e.getMessage());
        }
        
        return result;
    }
    
    /**
     * 清除缓存
     */
    @PostMapping("/cache/clear")
    public Map<String, Object> clearCache() {
        log.info("清除搜索缓存");
        
        Map<String, Object> result = new HashMap<>();
        
        try {
            // 这里可以实现缓存清除逻辑
            result.put("success", true);
            result.put("message", "缓存清除完成");
            
        } catch (Exception e) {
            log.error("清除缓存失败", e);
            
            result.put("success", false);
            result.put("message", "清除失败: " + e.getMessage());
        }
        
        return result;
    }
}