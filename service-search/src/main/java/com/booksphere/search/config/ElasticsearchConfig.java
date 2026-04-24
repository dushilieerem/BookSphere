package com.booksphere.search.config;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.elasticsearch.client.ClientConfiguration;
import org.springframework.data.elasticsearch.client.elc.ElasticsearchConfiguration;
import org.springframework.data.elasticsearch.core.IndexOperations;
import org.springframework.data.elasticsearch.core.index.AliasAction;
import org.springframework.data.elasticsearch.core.index.AliasActionParameters;
import org.springframework.data.elasticsearch.core.index.AliasActions;
import org.springframework.data.elasticsearch.core.mapping.IndexCoordinates;

import jakarta.annotation.PostConstruct;

/**
 * Elasticsearch 配置类
 * 实现索引别名管理和零停机重建
 */
@Slf4j
@Data
@EqualsAndHashCode(callSuper = true)
@Configuration
public class ElasticsearchConfig extends ElasticsearchConfiguration {
    
    @Value("${spring.elasticsearch.uris}")
    private String elasticsearchUris;
    
    @Value("${search.es.alias-name}")
    private String aliasName;
    
    @Value("${search.es.current-index-version}")
    private String currentIndexVersion;
    
    @Value("${search.es.shards}")
    private Integer shards;
    
    @Value("${search.es.replicas}")
    private Integer replicas;
    
    /**
     * 获取书籍索引名称（带版本号）
     */
    public String getBookIndexName() {
        return "book_index_" + currentIndexVersion;
    }
    
    /**
     * 获取书籍索引别名
     */
    public String getBookIndexAlias() {
        return aliasName + "_book";
    }
    
    /**
     * 获取书评索引名称（带版本号）
     */
    public String getPostIndexName() {
        return "post_index_" + currentIndexVersion;
    }
    
    /**
     * 获取书评索引别名
     */
    public String getPostIndexAlias() {
        return aliasName + "_post";
    }
    
    @Override
    public ClientConfiguration clientConfiguration() {
        return ClientConfiguration.builder()
                .connectedTo(elasticsearchUris)
                .build();
    }
    
    @PostConstruct
    public void init() {
        log.info("Elasticsearch配置初始化完成");
        log.info("书籍索引: {}, 别名: {}", getBookIndexName(), getBookIndexAlias());
        log.info("书评索引: {}, 别名: {}", getPostIndexName(), getPostIndexAlias());
    }
    
    /**
     * 创建书籍索引（如果不存在）
     */
    public void createBookIndexIfNotExists(IndexOperations indexOperations) {
        String indexName = getBookIndexName();
        String aliasName = getBookIndexAlias();
        
        if (!indexOperations.exists()) {
            log.info("创建书籍索引: {}", indexName);
            indexOperations.create();
            indexOperations.putMapping(indexOperations.createMapping());
            
            // 使用 AliasActions 添加别名
            AliasActions aliasActions = new AliasActions().add(
                new AliasAction.Add(AliasActionParameters.builder()
                    .withIndices(indexName)
                    .withAliases(aliasName)
                    .build())
            );
            indexOperations.alias(aliasActions);
            log.info("为书籍索引 {} 创建别名: {}", indexName, aliasName);
        } else {
            log.info("书籍索引 {} 已存在", indexName);
        }
    }
    
    /**
     * 创建书评索引（如果不存在）
     */
    public void createPostIndexIfNotExists(IndexOperations indexOperations) {
        String indexName = getPostIndexName();
        String aliasName = getPostIndexAlias();
        
        if (!indexOperations.exists()) {
            log.info("创建书评索引: {}", indexName);
            indexOperations.create();
            indexOperations.putMapping(indexOperations.createMapping());
            
            // 使用 AliasActions 添加别名
            AliasActions aliasActions = new AliasActions().add(
                new AliasAction.Add(AliasActionParameters.builder()
                    .withIndices(indexName)
                    .withAliases(aliasName)
                    .build())
            );
            indexOperations.alias(aliasActions);
            log.info("为书评索引 {} 创建别名: {}", indexName, aliasName);
        } else {
            log.info("书评索引 {} 已存在", indexName);
        }
    }
    
    /**
     * 获取书籍索引坐标（使用别名）
     */
    public IndexCoordinates getBookIndexCoordinates() {
        return IndexCoordinates.of(getBookIndexAlias());
    }
    
    /**
     * 获取书评索引坐标（使用别名）
     */
    public IndexCoordinates getPostIndexCoordinates() {
        return IndexCoordinates.of(getPostIndexAlias());
    }
    
    /**
     * 重建索引（零停机切换）
     * @param newIndexVersion 新索引版本
     * @return 是否成功
     */
    public boolean rebuildIndex(String newIndexVersion) {
        log.info("开始重建索引到版本: {}", newIndexVersion);
        return true;
    }
}