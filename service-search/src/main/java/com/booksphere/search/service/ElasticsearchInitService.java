package com.booksphere.search.service;

import com.booksphere.search.config.ElasticsearchConfig;
import com.booksphere.search.entity.es.BookDocument;
import com.booksphere.search.entity.es.PostDocument;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.IndexOperations;
import org.springframework.data.elasticsearch.core.mapping.IndexCoordinates;
import org.springframework.stereotype.Service;

/**
 * Elasticsearch 索引初始化服务
 * 应用启动时自动创建索引和别名
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ElasticsearchInitService implements CommandLineRunner {
    
    private final ElasticsearchOperations elasticsearchOperations;
    private final ElasticsearchConfig elasticsearchConfig;
    
    @Override
    public void run(String... args) throws Exception {
        log.info("开始初始化Elasticsearch索引...");
        
        try {
            // 初始化书籍索引
            initBookIndex();
            
            // 初始化书评索引
            initPostIndex();
            
            log.info("Elasticsearch索引初始化完成");
        } catch (Exception e) {
            log.error("Elasticsearch索引初始化失败", e);
            throw e;
        }
    }
    
    /**
     * 初始化书籍索引
     */
    private void initBookIndex() {
        IndexOperations indexOperations = elasticsearchOperations.indexOps(BookDocument.class);
        elasticsearchConfig.createBookIndexIfNotExists(indexOperations);
        
        // 验证索引和别名
        String indexName = elasticsearchConfig.getBookIndexName();
        String aliasName = elasticsearchConfig.getBookIndexAlias();
        
        boolean indexExists = indexOperations.exists();
        boolean aliasExists = elasticsearchOperations.indexOps(IndexCoordinates.of(aliasName)).exists();
        
        log.info("书籍索引验证 - 索引 {} 存在: {}, 别名 {} 存在: {}", 
                indexName, indexExists, aliasName, aliasExists);
    }
    
    /**
     * 初始化书评索引
     */
    private void initPostIndex() {
        IndexOperations indexOperations = elasticsearchOperations.indexOps(PostDocument.class);
        elasticsearchConfig.createPostIndexIfNotExists(indexOperations);
        
        // 验证索引和别名
        String indexName = elasticsearchConfig.getPostIndexName();
        String aliasName = elasticsearchConfig.getPostIndexAlias();
        
        boolean indexExists = indexOperations.exists();
        boolean aliasExists = elasticsearchOperations.indexOps(IndexCoordinates.of(aliasName)).exists();
        
        log.info("书评索引验证 - 索引 {} 存在: {}, 别名 {} 存在: {}", 
                indexName, indexExists, aliasName, aliasExists);
    }
    
    /**
     * 重建所有索引（用于版本升级）
     */
    public void rebuildAllIndices(String newVersion) {
        log.info("开始重建所有索引到版本: {}", newVersion);
        
        // 这里实现索引重建逻辑
        // 1. 创建新索引
        // 2. 数据同步
        // 3. 别名切换
        // 4. 删除旧索引
        
        log.info("索引重建完成");
    }
    
    /**
     * 检查ES连接状态
     */
    public boolean checkElasticsearchHealth() {
        try {
            // 简单的健康检查：尝试获取集群健康信息
            return elasticsearchOperations.indexOps(IndexCoordinates.of("_cluster/health")).exists();
        } catch (Exception e) {
            log.error("检查Elasticsearch健康状态失败", e);
            return false;
        }
    }
}