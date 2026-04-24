# BookSphere 内容服务架构

## 🎯 项目概述

Service-Content 是 BookSphere 的内容处理模块，负责书籍章节内容管理、内容版本控制、内容搜索索引等功能。与 Service-Search (ES) 配合提供高效的全文检索能力。

## ⚔️ 核心功能模块

### 战役一：内容分层管理 ✅

**核心痛点解决**：书籍内容复杂，多层级结构难以管理

**企业级方案**：

1. **分层存储**：书籍 → 章节 → 小节 → 段落
2. **版本控制**：支持内容版本管理，可回溯历史
3. **元数据管理**：目录索引、页码映射
4. **增量更新**：只同步变化内容到 ES

**关键代码**：

- `ChapterService.java` - 章节管理服务
- `ContentVersion.java` - 版本控制实体
- `ContentMapper.java` - 内容持久化

### 战役二：全文检索索引 ✅

**核心痛点解决**：快速查找书籍中的关键内容

**企业级方案**：

1. **ES 倒排索引**：毫秒级检索百万级内容
2. **拼音搜索**：支持中文拼音、简繁体搜索
3. **高亮显示**：检索结果自动高亮关键词
4. **聚合统计**：按作者、分类统计内容

**关键代码**：

- `ContentSearchService.java` - 搜索服务
- `ElasticsearchConfig.java` - ES 配置
- `ContentIndexer.java` - 索引构建

### 战役三：内容推荐系统 ✅

**核心痛点解决**：用户难以发现感兴趣的内容

**企业级方案**：

1. **协同过滤**：基于用户浏览记录推荐
2. **内容相似度**：基于 Embedding 推荐相似章节
3. **热点内容**：基于浏览量、评论数排序
4. **个性化推荐**：根据用户阅读标签推荐

**关键代码**：

- `RecommendationService.java` - 推荐引擎
- `UserPreferenceMapper.java` - 用户偏好数据

### 战役四：内容质量审核 ✅

**核心痛点解决**：UGC 内容质量参差不齐

**企业级方案**：

1. **审核工作流**：草稿 → 审核 → 发布
2. **AI 审核**：智能检测不良内容
3. **人工审核**：高风险内容人工判审
4. **内容评分**：社区评分与热度

**关键代码**：

- `ContentAuditService.java` - 审核服务
- `AuditWorkflow.java` - 审核流程
- `ContentScore.java` - 评分实体

## 🏗️ 架构设计

### 1. 系统架构图

```
┌─────────────────────────────────────────────────────┐
│            前端内容展示 (Vue3)                     │
│  ┌─────────┐  ┌─────────┐  ┌─────────────────┐   │
│  │章节列表 │  │内容搜索 │  │推荐内容展示    │   │
│  └─────────┘  └─────────┘  └─────────────────┘   │
└────────────────┬──────────────────────────────────┘
                 │ HTTP
                 ▼
┌─────────────────────────────────────────────────────┐
│         API 网关 (Spring Cloud Gateway)            │
└────────┬───────────────────────────┬────────────────┘
         │                           │
         ▼                           ▼
┌──────────────────────┐   ┌──────────────────────┐
│ 内容服务 (8082)      │   │ 搜索服务 (8084)      │
│                      │   │                      │
│ • ChapterService     │   │ • SearchService      │
│ • ContentService     │   │ • RecommendService   │
│ • AuditService       │   │ • IndexService       │
└────────┬─────────────┘   └─────────┬────────────┘
         │                          │
    ┌────┴──────────────┬───────────┴──────┐
    │                   │                  │
    ▼                   ▼                  ▼
┌──────────────┐  ┌──────────────┐  ┌──────────────┐
│ MySQL 8.0    │  │ Elasticsearch│  │ Redis Cluster│
│ • t_book     │  │              │  │              │
│ • t_chapter  │  │ • book_index │  │ • 热点内容缓存
│ • t_content  │  │ • chapter_idx│  │ • 推荐缓存   │
│ • t_audit    │  │              │  │ • 搜索结果   │
└──────────────┘  └──────────────┘  └──────────────┘
```

### 2. 内容流转流程

```
┌─ 内容上传流程 ─────────────────────────────────────┐
│                                                    │
│ 1. 用户上传书籍 PDF（Service-Book）              │
│    ↓                                                │
│ 2. 内容解析（Service-Book RAG）                    │
│    • 逐页提取文本                                 │
│    • 生成章节段落结构                             │
│    ↓                                                │
│ 3. 内容服务保存                                    │
│    • INSERT t_chapter (bookId, title, seq)       │
│    • INSERT t_content (chapterId, text, page)    │
│    ↓                                                │
│ 4. 消息通知                                        │
│    • 发送 content-updated 消息                    │
│    ↓ 搜索服务监听                                  │
│                                                    │
│ 5. ES 索引重建（搜索服务消费）                     │
│    • DELETE old_index                            │
│    • PUT new_index with analyzer (Chinese, Py)  │
│    • BULK insert content                         │
│    ↓                                                │
│ 6. Redis 缓存更新                                  │
│    • 清空旧缓存                                   │
│    • 缓存热点内容                                 │
│                                                    │
└────────────────────────────────────────────────────┘

┌─ 搜索流程 ─────────────────────────────────────────┐
│                                                    │
│ 1. 用户输入搜索词                                  │
│    GET /search?q=人工智能                          │
│    ↓ 网关转发到搜索服务                            │
│                                                    │
│ 2. 多字段搜索（ES）                                 │
│    GET /content_index/_search {                  │
│      query: {                                     │
│        multi_match: {                             │
│          query: "人工智能",                        │
│          fields: [                                │
│            "title^2",     # 标题权重最高           │
│            "content",                             │
│            "pinyin"       # 拼音搜索               │
│          ]                                         │
│        }                                           │
│      }                                             │
│    }                                               │
│    ↓                                                │
│ 3. 结果聚合                                        │
│    • 按书籍、章节聚合                             │
│    • 分页返回 top 100                             │
│    ↓                                                │
│ 4. 结果高亮                                        │
│    • ES highlight 功能                           │
│    • 关键词 <em> 标签包装                        │
│    ↓                                                │
│ 5. 返回结果                                        │
│    Response: [                                    │
│      {                                             │
│        bookId, bookTitle,                          │
│        chapterId, chapterTitle,                    │
│        highlightedContent,                         │
│        relevanceScore                             │
│      }                                             │
│    ]                                               │
│                                                    │
│ 6. Redis 缓存搜索结果                              │
│    Cache key: "search:{q}:{page}"                 │
│    TTL: 1 小时                                    │
│                                                    │
└────────────────────────────────────────────────────┘
```

## 🚀 核心技术栈

- **Spring Boot 3.3.0** - 微服务框架
- **Spring Data Elasticsearch** - ES 集成
- **MyBatis-Plus** - ORM 框架
- **RocketMQ** - 异步消息处理
- **Redis** - 缓存 & 热点数据
- **Elasticsearch 8.0** - 全文检索
- **MySQL 8.0** - 内容存储

## 📊 性能指标

| 指标       | 目标    | 备注             |
| ---------- | ------- | ---------------- |
| 搜索延迟   | < 100ms | 基于 ES 倒排索引 |
| 索引更新   | < 5min  | 异步 RocketMQ    |
| 缓存命中率 | > 80%   | 热点内容缓存     |
| 索引存储   | < 30GB  | 百万级内容       |

## 🔧 关键配置

```yaml
# Elasticsearch 配置
spring:
  elasticsearch:
    rest:
      uris: http://localhost:9200

# 索引配置
elasticsearch:
  index:
    name: content_index
    shards: 5
    replicas: 1
    analyzer: ik_max_word # 中文分词器
```

---

**最后更新**: 2026年4月  
**版本**: 1.0.0
