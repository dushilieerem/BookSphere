package com.booksphere.search.controller;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.booksphere.search.dto.SearchRequest;
import com.booksphere.search.dto.SearchResult;
import com.booksphere.search.service.SearchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;

/**
 * 全局搜索控制器
 * 提供统一的搜索API接口
 */
@Slf4j
@RestController
@RequestMapping("/api/search")
@RequiredArgsConstructor
public class SearchController {
    
    private final SearchService searchService;
    
    /**
     * 全局搜索接口
     */
    @PostMapping("/global")
    @SentinelResource(
            value = "searchGlobal",
            blockHandler = "searchGlobalBlockHandler",
            fallback = "searchGlobalFallback"
    )
    public SearchResult<Object> searchGlobal(@Valid @RequestBody SearchRequest request) {
        log.info("全局搜索请求: keyword={}, type={}, page={}, size={}", 
                request.getKeyword(), request.getType(), request.getPage(), request.getSize());
        
        return searchService.globalSearch(request);
    }
    
    /**
     * 快速搜索接口（简化参数）
     */
    @GetMapping("/quick")
    @SentinelResource(
            value = "searchQuick",
            blockHandler = "searchQuickBlockHandler",
            fallback = "searchQuickFallback"
    )
    public SearchResult<Object> searchQuick(
            @RequestParam String keyword,
            @RequestParam(defaultValue = "all") String type,
            @RequestParam(defaultValue = "0") Integer page,
            @RequestParam(defaultValue = "20") Integer size) {
        
        SearchRequest request = new SearchRequest();
        request.setKeyword(keyword);
        request.setType(type);
        request.setPage(page);
        request.setSize(size);
        
        return searchService.globalSearch(request);
    }
    
    /**
     * 搜索建议（自动补全）
     */
    @GetMapping("/suggest")
    @SentinelResource(value = "searchSuggest")
    public SearchResult<Object> searchSuggest(@RequestParam String prefix) {
        log.info("搜索建议请求: prefix={}", prefix);
        
        // 这里可以调用ES的suggest功能
        // 暂时返回搜索结果
        SearchRequest request = new SearchRequest();
        request.setKeyword(prefix);
        request.setSize(5);  // 只返回前5条
        
        return searchService.globalSearch(request);
    }
    
    /**
     * 搜索聚合分析
     */
    @PostMapping("/aggregation")
    @SentinelResource(value = "searchAggregation")
    public SearchResult<Object> searchAggregation(@Valid @RequestBody SearchRequest request) {
        log.info("搜索聚合分析请求: keyword={}", request.getKeyword());
        
        request.setAggregation(true);
        return searchService.globalSearch(request);
    }
    
    /**
     * 健康检查接口
     */
    @GetMapping("/health")
    public String health() {
        return "Search Service is healthy";
    }
    
    // ========== Sentinel 熔断降级处理 ==========
    
    /**
     * 全局搜索限流处理
     */
    public SearchResult<Object> searchGlobalBlockHandler(SearchRequest request, BlockException e) {
        log.warn("全局搜索被限流: keyword={}, exception={}", request.getKeyword(), e.getClass().getSimpleName());
        
        SearchResult<Object> result = SearchResult.error("系统繁忙，请稍后重试");
        result.setTook(0L);
        return result;
    }
    
    /**
     * 全局搜索降级处理
     */
    public SearchResult<Object> searchGlobalFallback(SearchRequest request, Throwable e) {
        log.error("全局搜索降级: keyword={}, error={}", request.getKeyword(), e.getMessage());
        
        // 降级到MySQL搜索
        return searchService.fallbackSearch(request);
    }
    
    /**
     * 快速搜索限流处理
     */
    public SearchResult<Object> searchQuickBlockHandler(
            String keyword, String type, Integer page, Integer size, BlockException e) {
        log.warn("快速搜索被限流: keyword={}, exception={}", keyword, e.getClass().getSimpleName());
        
        SearchResult<Object> result = SearchResult.error("系统繁忙，请稍后重试");
        result.setTook(0L);
        return result;
    }
    
    /**
     * 快速搜索降级处理
     */
    public SearchResult<Object> searchQuickFallback(
            String keyword, String type, Integer page, Integer size, Throwable e) {
        log.error("快速搜索降级: keyword={}, error={}", keyword, e.getMessage());
        
        SearchRequest request = new SearchRequest();
        request.setKeyword(keyword);
        request.setType(type);
        request.setPage(page);
        request.setSize(size);
        
        // 降级到MySQL搜索
        return searchService.fallbackSearch(request);
    }
}