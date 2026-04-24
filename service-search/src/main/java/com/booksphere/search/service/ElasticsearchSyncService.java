package com.booksphere.search.service;

import com.booksphere.search.entity.es.BookDocument;
import com.booksphere.search.entity.es.PostDocument;
import com.booksphere.search.mapper.BookMapper;
import com.booksphere.search.mapper.PostMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Elasticsearch 数据同步服务
 * 负责MySQL到ES的数据同步
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ElasticsearchSyncService {
    
    private final ElasticsearchOperations elasticsearchOperations;
    private final BookMapper bookMapper;
    private final PostMapper postMapper;
    private final ElasticsearchInitService elasticsearchInitService;
    
    // 用于异步处理的线程池
    private final ExecutorService executorService = Executors.newFixedThreadPool(4);
    
    /**
     * 同步单个书籍到ES
     */
    @Retryable(retryFor = Exception.class, maxAttempts = 3, backoff = @Backoff(delay = 1000))
    public void syncBookToEs(Long bookId) {
        try {
            log.debug("开始同步书籍到ES: bookId={}", bookId);
            
            // 从MySQL查询书籍数据
            BookDocument bookDocument = bookMapper.selectBookForEs(bookId);
            if (bookDocument == null) {
                log.warn("书籍不存在: bookId={}", bookId);
                return;
            }
            
            // 保存到ES
            elasticsearchOperations.save(bookDocument);
            
            log.info("书籍同步到ES成功: bookId={}, title={}", bookId, bookDocument.getTitle());
            
        } catch (Exception e) {
            log.error("同步书籍到ES失败: bookId={}", bookId, e);
            throw new RuntimeException("书籍同步失败", e);
        }
    }
    
    /**
     * 同步单个书评到ES
     */
    @Retryable(retryFor = Exception.class, maxAttempts = 3, backoff = @Backoff(delay = 1000))
    public void syncPostToEs(Long postId) {
        try {
            log.debug("开始同步书评到ES: postId={}", postId);
            
            // 从MySQL查询书评数据
            PostDocument postDocument = postMapper.selectPostForEs(postId);
            if (postDocument == null) {
                log.warn("书评不存在: postId={}", postId);
                return;
            }
            
            // 保存到ES
            elasticsearchOperations.save(postDocument);
            
            log.info("书评同步到ES成功: postId={}", postId);
            
        } catch (Exception e) {
            log.error("同步书评到ES失败: postId={}", postId, e);
            throw new RuntimeException("书评同步失败", e);
        }
    }
    
    /**
     * 从ES删除书籍
     */
    public void deleteBookFromEs(Long bookId) {
        try {
            elasticsearchOperations.delete(bookId.toString(), BookDocument.class);
            log.info("从ES删除书籍成功: bookId={}", bookId);
        } catch (Exception e) {
            log.error("从ES删除书籍失败: bookId={}", bookId, e);
        }
    }
    
    /**
     * 从ES删除书评
     */
    public void deletePostFromEs(Long postId) {
        try {
            elasticsearchOperations.delete(postId.toString(), PostDocument.class);
            log.info("从ES删除书评成功: postId={}", postId);
        } catch (Exception e) {
            log.error("从ES删除书评失败: postId={}", postId, e);
        }
    }
    
    /**
     * 全量同步书籍数据到ES
     */
    @Transactional(readOnly = true)
    public void fullSyncBooksToEs() {
        log.info("开始全量同步书籍数据到ES...");
        
        try {
            // 检查ES连接
            if (!elasticsearchInitService.checkElasticsearchHealth()) {
                throw new RuntimeException("Elasticsearch连接失败");
            }
            
            int page = 0;
            int pageSize = 1000;
            int totalSynced = 0;
            
            while (true) {
                // 分页查询书籍数据
                List<BookDocument> books = bookMapper.selectBooksForEs(page * pageSize, pageSize);
                if (books.isEmpty()) {
                    break;
                }
                
                // 批量保存到ES
                elasticsearchOperations.save(books);
                
                totalSynced += books.size();
                log.info("全量同步书籍进度: 已同步 {} 条记录", totalSynced);
                
                page++;
                
                // 每批处理完后稍微休息，避免给ES太大压力
                if (books.size() == pageSize) {
                    Thread.sleep(100);
                }
            }
            
            log.info("全量同步书籍数据完成，共同步 {} 条记录", totalSynced);
            
        } catch (Exception e) {
            log.error("全量同步书籍数据失败", e);
            throw new RuntimeException("全量同步失败", e);
        }
    }
    
    /**
     * 全量同步书评数据到ES
     */
    @Transactional(readOnly = true)
    public void fullSyncPostsToEs() {
        log.info("开始全量同步书评数据到ES...");
        
        try {
            // 检查ES连接
            if (!elasticsearchInitService.checkElasticsearchHealth()) {
                throw new RuntimeException("Elasticsearch连接失败");
            }
            
            int page = 0;
            int pageSize = 1000;
            int totalSynced = 0;
            
            while (true) {
                // 分页查询书评数据
                List<PostDocument> posts = postMapper.selectPostsForEs(page * pageSize, pageSize);
                if (posts.isEmpty()) {
                    break;
                }
                
                // 批量保存到ES
                elasticsearchOperations.save(posts);
                
                totalSynced += posts.size();
                log.info("全量同步书评进度: 已同步 {} 条记录", totalSynced);
                
                page++;
                
                // 每批处理完后稍微休息，避免给ES太大压力
                if (posts.size() == pageSize) {
                    Thread.sleep(100);
                }
            }
            
            log.info("全量同步书评数据完成，共同步 {} 条记录", totalSynced);
            
        } catch (Exception e) {
            log.error("全量同步书评数据失败", e);
            throw new RuntimeException("全量同步失败", e);
        }
    }
    
    /**
     * 异步同步书籍到ES
     */
    public CompletableFuture<Void> asyncSyncBookToEs(Long bookId) {
        return CompletableFuture.runAsync(() -> {
            try {
                syncBookToEs(bookId);
            } catch (Exception e) {
                log.error("异步同步书籍失败: bookId={}", bookId, e);
            }
        }, executorService);
    }
    
    /**
     * 异步同步书评到ES
     */
    public CompletableFuture<Void> asyncSyncPostToEs(Long postId) {
        return CompletableFuture.runAsync(() -> {
            try {
                syncPostToEs(postId);
            } catch (Exception e) {
                log.error("异步同步书评失败: postId={}", postId, e);
            }
        }, executorService);
    }
    
    /**
     * 批量同步书籍到ES
     */
    public void batchSyncBooksToEs(List<Long> bookIds) {
        log.info("批量同步书籍到ES: {} 条记录", bookIds.size());
        
        CompletableFuture<?>[] futures = bookIds.stream()
                .map(this::asyncSyncBookToEs)
                .toArray(CompletableFuture[]::new);
        
        CompletableFuture.allOf(futures).join();
        log.info("批量同步书籍完成");
    }
    
    /**
     * 批量同步书评到ES
     */
    public void batchSyncPostsToEs(List<Long> postIds) {
        log.info("批量同步书评到ES: {} 条记录", postIds.size());
        
        CompletableFuture<?>[] futures = postIds.stream()
                .map(this::asyncSyncPostToEs)
                .toArray(CompletableFuture[]::new);
        
        CompletableFuture.allOf(futures).join();
        log.info("批量同步书评完成");
    }
}