package com.booksphere.search.service;

import com.booksphere.search.config.ElasticsearchConfig;
import com.booksphere.search.dto.SearchRequest;
import com.booksphere.search.dto.SearchResult;
import com.booksphere.search.entity.es.BookDocument;
import com.booksphere.search.entity.es.PostDocument;
import com.booksphere.search.mapper.BookMapper;
import com.booksphere.search.mapper.PostMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.data.elasticsearch.core.query.Criteria;
import org.springframework.data.elasticsearch.core.query.CriteriaQuery;
import org.springframework.data.elasticsearch.core.query.HighlightQuery;
import org.springframework.data.elasticsearch.core.query.highlight.Highlight;
import org.springframework.data.elasticsearch.core.query.highlight.HighlightField;
import org.springframework.data.elasticsearch.core.query.highlight.HighlightParameters;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 全局搜索服务
 * 支持多字段动态权重打分、高亮、复杂筛选
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SearchService {
    
    private final ElasticsearchOperations elasticsearchOperations;
    private final BookMapper bookMapper;
    private final PostMapper postMapper;
    private final ElasticsearchConfig elasticsearchConfig;
    
    /**
     * 全局搜索（书籍 + 书评）
     */
    public SearchResult<Object> globalSearch(SearchRequest request) {
        long startTime = System.currentTimeMillis();
        
        try {
            request.validate();
            
            if ("book".equals(request.getType())) {
                // 只搜索书籍
                SearchResult<BookDocument> bookResult = searchBooks(request);
                return convertResult(bookResult);
            } else if ("post".equals(request.getType())) {
                // 只搜索书评
                SearchResult<PostDocument> postResult = searchPosts(request);
                return convertResult(postResult);
            } else {
                // 搜索全部（书籍 + 书评）
                // 这里可以优化为同时搜索两个索引，然后合并结果
                SearchResult<BookDocument> bookResult = searchBooks(request);
                SearchResult<PostDocument> postResult = searchPosts(request);
                
                // 合并结果（简单实现，实际应该按相关性排序）
                List<Object> mergedData = new ArrayList<>();
                mergedData.addAll(bookResult.getData());
                mergedData.addAll(postResult.getData());
                
                long total = bookResult.getTotal() + postResult.getTotal();
                long took = System.currentTimeMillis() - startTime;
                
                SearchResult<Object> result = SearchResult.success(
                        mergedData, total, request.getPage(), request.getSize(), took);
                
                // 设置高亮信息
                Map<String, List<String>> highlights = new HashMap<>();
                if (bookResult.getHighlights() != null) {
                    highlights.putAll(bookResult.getHighlights());
                }
                if (postResult.getHighlights() != null) {
                    highlights.putAll(postResult.getHighlights());
                }
                result.setHighlights(highlights);
                
                return result;
            }
            
        } catch (Exception e) {
            log.error("全局搜索失败", e);
            long took = System.currentTimeMillis() - startTime;
            SearchResult<Object> result = SearchResult.error("搜索失败: " + e.getMessage());
            result.setTook(took);
            return result;
        }
    }
    
    /**
     * 搜索书籍
     */
    public SearchResult<BookDocument> searchBooks(SearchRequest request) {
        long startTime = System.currentTimeMillis();
        
        try {
            Criteria criteria = buildBookCriteria(request);
            Pageable pageable = PageRequest.of(request.getPage(), request.getSize());
            
            CriteriaQuery query = new CriteriaQuery(criteria, pageable);
            
            // 设置排序
            if (!"relevance".equals(request.getSortField())) {
                query.addSort(Sort.by(
                        request.getSortDirection().equals("asc") ? 
                        Sort.Direction.ASC : 
                        Sort.Direction.DESC, 
                        request.getSortField()
                ));
            }
            
            // 设置高亮
            if (request.getHighlight() && request.getKeyword() != null && !request.getKeyword().trim().isEmpty()) {
                HighlightParameters parameters = HighlightParameters.builder()
                        .withPreTags("<em>")
                        .withPostTags("</em>")
                        .build();
                
                HighlightField titleField = new HighlightField("title");
                HighlightField authorField = new HighlightField("author");
                HighlightField aiSummaryField = new HighlightField("aiSummary");
                
                Highlight highlight = new Highlight(parameters, Arrays.asList(titleField, authorField, aiSummaryField));
                query.setHighlightQuery(new HighlightQuery(highlight, BookDocument.class));
            }
            
            // 执行搜索
            SearchHits<BookDocument> searchHits = elasticsearchOperations.search(
                    query, BookDocument.class, elasticsearchConfig.getBookIndexCoordinates());
            
            // 处理结果
            List<BookDocument> books = searchHits.getSearchHits().stream()
                    .map(SearchHit::getContent)
                    .collect(Collectors.toList());
            
            // 处理高亮
            Map<String, List<String>> highlights = new HashMap<>();
            if (request.getHighlight()) {
                for (SearchHit<BookDocument> hit : searchHits.getSearchHits()) {
                    if (hit.getHighlightFields() != null && !hit.getHighlightFields().isEmpty()) {
                        highlights.put(hit.getId(), hit.getHighlightFields().values().stream()
                                .flatMap(List::stream)
                                .collect(Collectors.toList()));
                    }
                }
            }
            
            long took = System.currentTimeMillis() - startTime;
            SearchResult<BookDocument> result = SearchResult.success(
                    books, searchHits.getTotalHits(), request.getPage(), request.getSize(), took);
            result.setHighlights(highlights);
            
            log.debug("书籍搜索完成: keyword={}, total={}, took={}ms", 
                    request.getKeyword(), searchHits.getTotalHits(), took);
            
            return result;
            
        } catch (Exception e) {
            log.error("书籍搜索失败", e);
            long took = System.currentTimeMillis() - startTime;
            SearchResult<BookDocument> result = SearchResult.error("书籍搜索失败: " + e.getMessage());
            result.setTook(took);
            return result;
        }
    }
    
    /**
     * 搜索书评
     */
    public SearchResult<PostDocument> searchPosts(SearchRequest request) {
        long startTime = System.currentTimeMillis();
        
        try {
            Criteria criteria = buildPostCriteria(request);
            Pageable pageable = PageRequest.of(request.getPage(), request.getSize());
            
            CriteriaQuery query = new CriteriaQuery(criteria, pageable);
            
            // 设置排序
            if (!"relevance".equals(request.getSortField())) {
                query.addSort(Sort.by(
                        request.getSortDirection().equals("asc") ? 
                        Sort.Direction.ASC : 
                        Sort.Direction.DESC, 
                        request.getSortField()
                ));
            }
            
            // 设置高亮
            if (request.getHighlight() && request.getKeyword() != null && !request.getKeyword().trim().isEmpty()) {
                HighlightParameters parameters = HighlightParameters.builder()
                        .withPreTags("<em>")
                        .withPostTags("</em>")
                        .build();
                
                HighlightField contentField = new HighlightField("content");
                HighlightField usernameField = new HighlightField("username");
                HighlightField bookTitleField = new HighlightField("bookTitle");
                
                Highlight highlight = new Highlight(parameters, Arrays.asList(contentField, usernameField, bookTitleField));
                query.setHighlightQuery(new HighlightQuery(highlight, PostDocument.class));
            }
            
            // 执行搜索
            SearchHits<PostDocument> searchHits = elasticsearchOperations.search(
                    query, PostDocument.class, elasticsearchConfig.getPostIndexCoordinates());
            
            // 处理结果
            List<PostDocument> posts = searchHits.getSearchHits().stream()
                    .map(SearchHit::getContent)
                    .collect(Collectors.toList());
            
            // 处理高亮
            Map<String, List<String>> highlights = new HashMap<>();
            if (request.getHighlight()) {
                for (SearchHit<PostDocument> hit : searchHits.getSearchHits()) {
                    if (hit.getHighlightFields() != null && !hit.getHighlightFields().isEmpty()) {
                        highlights.put(hit.getId(), hit.getHighlightFields().values().stream()
                                .flatMap(List::stream)
                                .collect(Collectors.toList()));
                    }
                }
            }
            
            long took = System.currentTimeMillis() - startTime;
            SearchResult<PostDocument> result = SearchResult.success(
                    posts, searchHits.getTotalHits(), request.getPage(), request.getSize(), took);
            result.setHighlights(highlights);
            
            log.debug("书评搜索完成: keyword={}, total={}, took={}ms", 
                    request.getKeyword(), searchHits.getTotalHits(), took);
            
            return result;
            
        } catch (Exception e) {
            log.error("书评搜索失败", e);
            long took = System.currentTimeMillis() - startTime;
            SearchResult<PostDocument> result = SearchResult.error("书评搜索失败: " + e.getMessage());
            result.setTook(took);
            return result;
        }
    }
    
    /**
     * 构建书籍搜索条件
     */
    private Criteria buildBookCriteria(SearchRequest request) {
        Criteria criteria = new Criteria();
        
        // 关键词搜索（多字段权重）
        if (request.getKeyword() != null && !request.getKeyword().trim().isEmpty()) {
            String keyword = request.getKeyword().trim();
            
            // 多字段搜索，设置不同权重
            // title权重最高，author中等，aiSummary最低
            Criteria keywordCriteria = new Criteria("title").contains(keyword).boost(5.0f)
                    .or(new Criteria("author").contains(keyword).boost(3.0f))
                    .or(new Criteria("aiSummary").contains(keyword).boost(1.0f));
            
            criteria = criteria.and(keywordCriteria);
        }
        
        // 分类筛选
        if (request.getCategory() != null && !request.getCategory().trim().isEmpty()) {
            criteria = criteria.and(new Criteria("category").is(request.getCategory()));
        }
        
        // 标签筛选
        if (request.getTags() != null && !request.getTags().isEmpty()) {
            Criteria tagsCriteria = new Criteria("tags");
            for (String tag : request.getTags()) {
                tagsCriteria = tagsCriteria.is(tag);
            }
            criteria = criteria.and(tagsCriteria);
        }
        
        // 作者筛选
        if (request.getAuthor() != null && !request.getAuthor().trim().isEmpty()) {
            criteria = criteria.and(new Criteria("author").is(request.getAuthor()));
        }
        
        // 评分范围筛选
        if (request.getMinRating() != null || request.getMaxRating() != null) {
            Criteria ratingCriteria = new Criteria("rating");
            if (request.getMinRating() != null) {
                ratingCriteria = ratingCriteria.greaterThanEqual(request.getMinRating());
            }
            if (request.getMaxRating() != null) {
                ratingCriteria = ratingCriteria.lessThanEqual(request.getMaxRating());
            }
            criteria = criteria.and(ratingCriteria);
        }
        
        // 价格范围筛选
        if (request.getMinPrice() != null || request.getMaxPrice() != null) {
            Criteria priceCriteria = new Criteria("price");
            if (request.getMinPrice() != null) {
                priceCriteria = priceCriteria.greaterThanEqual(request.getMinPrice());
            }
            if (request.getMaxPrice() != null) {
                priceCriteria = priceCriteria.lessThanEqual(request.getMaxPrice());
            }
            criteria = criteria.and(priceCriteria);
        }
        
        // 推荐筛选
        if (request.getRecommended() != null) {
            criteria = criteria.and(new Criteria("recommended").is(request.getRecommended()));
        }
        
        return criteria;
    }
    
    /**
     * 构建书评搜索条件
     */
    private Criteria buildPostCriteria(SearchRequest request) {
        Criteria criteria = new Criteria();
        
        // 关键词搜索（多字段权重）
        if (request.getKeyword() != null && !request.getKeyword().trim().isEmpty()) {
            String keyword = request.getKeyword().trim();
            
            // 多字段搜索，设置不同权重
            // content权重最高，bookTitle中等，username最低
            Criteria keywordCriteria = new Criteria("content").contains(keyword).boost(5.0f)
                    .or(new Criteria("bookTitle").contains(keyword).boost(3.0f))
                    .or(new Criteria("username").contains(keyword).boost(1.0f));
            
            criteria = criteria.and(keywordCriteria);
        }
        
        // AI辅助筛选
        if (request.getAiAssisted() != null) {
            criteria = criteria.and(new Criteria("aiAssisted").is(request.getAiAssisted()));
        }
        
        // 评分筛选
        if (request.getMinRating() != null) {
            criteria = criteria.and(new Criteria("rating").greaterThanEqual(request.getMinRating()));
        }
        
        // 状态筛选（只显示正常状态）
        criteria = criteria.and(new Criteria("status").is(0));
        
        return criteria;
    }
    
    /**
     * 降级搜索（当ES不可用时使用MySQL搜索）
     */
    public SearchResult<Object> fallbackSearch(SearchRequest request) {
        long startTime = System.currentTimeMillis();
        
        try {
            request.validate();
            
            if ("book".equals(request.getType())) {
                // MySQL书籍搜索
                List<BookDocument> books = bookMapper.selectBooksForEs(
                        request.getPage() * request.getSize(), request.getSize());
                
                // 简单的关键词过滤
                if (request.getKeyword() != null && !request.getKeyword().trim().isEmpty()) {
                    String keyword = request.getKeyword().toLowerCase();
                    books = books.stream()
                            .filter(book -> 
                                    (book.getTitle() != null && book.getTitle().toLowerCase().contains(keyword)) ||
                                    (book.getAuthor() != null && book.getAuthor().toLowerCase().contains(keyword)) ||
                                    (book.getAiSummary() != null && book.getAiSummary().toLowerCase().contains(keyword)))
                            .limit(request.getSize())
                            .collect(Collectors.toList());
                }
                
                long total = books.size();
                long took = System.currentTimeMillis() - startTime;
                
                SearchResult<Object> result = SearchResult.success(
                        new ArrayList<>(books), total, request.getPage(), request.getSize(), took);
                result.setFallback(true);
                
                log.warn("使用MySQL降级搜索书籍: keyword={}, results={}", request.getKeyword(), total);
                
                return result;
                
            } else if ("post".equals(request.getType())) {
                // MySQL书评搜索
                List<PostDocument> posts = postMapper.selectPostsForEs(
                        request.getPage() * request.getSize(), request.getSize());
                
                // 简单的关键词过滤
                if (request.getKeyword() != null && !request.getKeyword().trim().isEmpty()) {
                    String keyword = request.getKeyword().toLowerCase();
                    posts = posts.stream()
                            .filter(post -> 
                                    (post.getContent() != null && post.getContent().toLowerCase().contains(keyword)) ||
                                    (post.getBookTitle() != null && post.getBookTitle().toLowerCase().contains(keyword)))
                            .limit(request.getSize())
                            .collect(Collectors.toList());
                }
                
                long total = posts.size();
                long took = System.currentTimeMillis() - startTime;
                
                SearchResult<Object> result = SearchResult.success(
                        new ArrayList<>(posts), total, request.getPage(), request.getSize(), took);
                result.setFallback(true);
                
                log.warn("使用MySQL降级搜索书评: keyword={}, results={}", request.getKeyword(), total);
                
                return result;
                
            } else {
                // 搜索全部（简单合并）
                List<BookDocument> books = bookMapper.selectBooksForEs(0, request.getSize() / 2);
                List<PostDocument> posts = postMapper.selectPostsForEs(0, request.getSize() / 2);
                
                List<Object> merged = new ArrayList<>();
                merged.addAll(books);
                merged.addAll(posts);
                
                long total = merged.size();
                long took = System.currentTimeMillis() - startTime;
                
                SearchResult<Object> result = SearchResult.success(merged, total, request.getPage(), request.getSize(), took);
                result.setFallback(true);
                
                log.warn("使用MySQL降级全局搜索: keyword={}, results={}", request.getKeyword(), total);
                
                return result;
            }
            
        } catch (Exception e) {
            log.error("降级搜索失败", e);
            long took = System.currentTimeMillis() - startTime;
            SearchResult<Object> result = SearchResult.error("降级搜索失败: " + e.getMessage());
            result.setTook(took);
            result.setFallback(true);
            return result;
        }
    }
    
    /**
     * 转换搜索结果类型
     */
    @SuppressWarnings("unchecked")
    private <T> SearchResult<Object> convertResult(SearchResult<T> original) {
        SearchResult<Object> result = new SearchResult<>();
        result.setTotal(original.getTotal());
        result.setPage(original.getPage());
        result.setSize(original.getSize());
        result.setTotalPages(original.getTotalPages());
        result.setData(new ArrayList<>(original.getData()));
        result.setHighlights(original.getHighlights());
        result.setTook(original.getTook());
        result.setCached(original.getCached());
        result.setFallback(original.getFallback());
        result.setError(original.getError());
        return result;
    }
}