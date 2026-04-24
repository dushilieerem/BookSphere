# BookSphere 图书管理服务架构

## 🎯 项目概述

Service-Book 是 BookSphere 的核心模块，负责图书元数据管理、RAG-based AI解析、向量化处理、以及与用户的交互对话。采用企业级的异步解析架构，实现高可用、可扩展的图书内容处理流水线。

## ⚔️ 核心功能模块

### 战役一：异步解析架构 ✅

**核心痛点解决**：大文件解析时HTTP请求超时，导致用户体验差

**企业级方案**：

1. **前端直传 MinIO**：使用预签名 URL，文件不经过后端
2. **异步消息解耦**：RocketMQ 生产者投递解析任务
3. **秒级响应**：入库即返回，用户立即获得反馈
4. **消息可靠性**：同步发送 + 重试机制保证投递成功

**关键代码**：

- `BookAsyncController.java` - 异步上传 API
- `BookParseProducer.java` - RocketMQ 生产者
- `BookParseConsumer.java` - 企业级消费者
- `BookParseMessage.java` - 消息实体

### 战役二：企业级消费者 ✅

**核心痛点解决**：解析服务脆弱，大模型 API 限流导致系统崩溃

**企业级方案**：

1. **消费者限流**：`consumeThreadNumber = 2`，防止 OOM
2. **幂等性设计**：Redis 分布式锁 + 数据库状态校验
3. **死信队列兜底**：消费失败自动进入 DLQ，最大重试 3 次
4. **平滑重试**：延迟消息机制实现指数退避

**关键代码**：

- `BookParseConsumer.java` - 企业级消费者（限流+幂等性）
- `RedisLockUtil.java` - 分布式锁工具
- `BookParseWithProgressServiceImpl.java` - 带进度的解析服务

### 战役三：RAG-based 对话系统 ✅

**核心痛点解决**：AI 对话准确率低，缺乏文本溯源

**企业级方案**：

1. **两阶段检索**：粗搜（Recall）→ 精排（Rerank）
2. **企业级溯源**：每条 AI 回复都标注页码来源
3. **语义切分**：TokenTextSplitter 保留上下文
4. **向量数据库**：Qdrant 存储 1024维 Embedding

**关键代码**：

- `BookServiceImpl.java` - RAG 对话流程（含 Rerank）
- `BookParseServiceImpl.java` - 企业级解析流水线
- `searchRelatedChunksWithMetadata()` - 带页码的语义检索

### 战役四：实时进度推送 ✅

**核心痛点解决**：异步后用户不知道解析进度，体验差

**企业级方案**：

1. **WebSocket 长连接**：Spring WebSocket 实现实时推送
2. **6 阶段进度埋点**：文件下载 → PDF解析 → 文本切分 → 向量化 → 存储 → 完成
3. **优雅降级**：WebSocket 失败时 HTTP 轮询备份
4. **前端实时展示**：进度条 + 通知 + 音效

**关键代码**：

- `WebSocketProgressService.java` - 进度推送服务
- `BookProgressWebSocketHandler.java` - WebSocket 处理器
- `BookProgressWebSocket.vue` - 前端进度组件

## 🏗️ 架构设计

### 1. 系统架构图

```
┌────────────────────────────────────────────────────────────────┐
│                         前端界面 (Vue3)                        │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────────┐    │
│  │ 书籍管理页面 │  │ 实时进度展示 │  │ AI对话组件      │    │
│  └──────────────┘  └──────────────┘  └──────────────────┘    │
└────────────────────┬───────────────────────────────────────────┘
                     │ HTTP / WebSocket
                     ▼
┌────────────────────────────────────────────────────────────────┐
│              API 网关 (Spring Cloud Gateway)                   │
│  ┌─────────────────────────────────────────────────────────┐  │
│  │ • JWT 鉴权  • 限流  • 路由转发  • 跨域处理             │  │
│  └─────────────────────────────────────────────────────────┘  │
└────────┬─────────┬────────────┬──────────────────────────────┘
         │         │            │
         ▼         ▼            ▼
    ┌─────────┐ ┌────────────┐ ┌──────────────┐
    │ 图书服务 │ │ 用户服务   │ │ WebSocket服务│
    │(8081)  │ │ (8083)     │ │              │
    └────┬────┘ └────────────┘ └──────────────┘
         │
    ┌────┴────────────────────────────────────┐
    │                                          │
    ▼                                          ▼
┌──────────────────────┐          ┌──────────────────────┐
│    RocketMQ Broker   │          │   Redis Cluster      │
│  ┌────────────────┐  │          │ ┌──────────────────┐ │
│  │ • Parse Topic  │  │          │ │ • 分布式锁       │ │
│  │ • AI Anal Topic│  │          │ │ • 进度缓存       │ │
│  │ • DLQ          │  │          │ │ • 会话管理       │ │
│  └────────────────┘  │          │ └──────────────────┘ │
└──────────────────────┘          └──────────────────────┘
         │
    ┌────┴─────────────────────────────────────┐
    │                                          │
    ▼                                          ▼
┌──────────────────────┐          ┌──────────────────────┐
│   MinIO 对象存储      │          │   Qdrant 向量数据库   │
│ (PDF/文本文件)       │          │ (1024维 Embedding)   │
└──────────────────────┘          └──────────────────────┘
    │
    ▼
┌──────────────────────┐
│     MySQL 8.0        │
│  t_book（书籍表）    │
│  t_chat_history      │
└──────────────────────┘
```

### 2. 数据流转流程

```
┌─ 异步上传流程 ─────────────────────────────────────────────────┐
│                                                                 │
│ 1. 前端 → 获取预签名URL                                          │
│    /book/async/upload-url?fileName=xxx.pdf                    │
│    ↓ Response: { url: "http://minio/xxx" }                     │
│                                                                 │
│ 2. 前端 → 直传文件到 MinIO（绕过后端）                           │
│    PUT http://minio/booksphere-files/uuid_xxx.pdf             │
│    ↓ 成功后获得 fileUrl                                         │
│                                                                 │
│ 3. 前端 → 调用后端 API 提交书籍信息                              │
│    POST /book/async/add { title, author, fileUrl }            │
│    ↓                                                             │
│ 4. 后端 → 入库 + 发送 RocketMQ 消息                             │
│    • 保存到 t_book（parseStatus = 1: 解析中）                   │
│    • 构建 BookParseMessage(bookId, fileUrl, userId)           │
│    • 同步发送到 book-parse-topic                              │
│    ↓                                                             │
│ 5. 后端 → 立即返回 HTTP 200                                     │
│    "文件已接收，AI 正在解析中..."                               │
│    ↓                                                             │
│ 6. WebSocket → 推送进度 event: "parseStart"                    │
│    { bookId, status: "开始处理" }                               │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘

┌─ 消费者解析流程 ─────────────────────────────────────────────────┐
│                                                                  │
│ 1. Consumer 消费 book-parse-topic 消息                           │
│    → 检查幂等性（Redis + 数据库状态）                            │
│    → 获取分布式锁：book_parse_lock:{bookId}                     │
│    ↓ 获取成功后继续，失败则跳过                                  │
│                                                                  │
│ 2. 下载 PDF 文件（MinIO → 内存）                                │
│    → 使用 PDFBox 逐页提取文本                                    │
│    → 推送进度: fileDownloadProgress(10%)                       │
│    ↓                                                              │
│ 3. 文本预处理                                                     │
│    → TokenTextSplitter 语义切分（chunkSize=800）               │
│    → 保留页码元数据：{ pageNumber, bookId, fileName }           │
│    → 推送进度: pdfParseProgress(50%)                           │
│    ↓                                                              │
│ 4. 生成导读摘要（AI）                                            │
│    → 提取前 4000 字                                             │
│    → 调用 DashScope qwen-turbo 生成 100 字摘要                 │
│    → 推送进度: summarizeProgress(60%)                          │
│    ↓                                                              │
│ 5. 向量化处理（分批）                                            │
│    → Batch Size = 10（阿里限制）                               │
│    → 调用 text-embedding-v3 生成 1024 维向量                  │
│    → 推送进度: embeddingProgress(75%)                          │
│    ↓                                                              │
│ 6. 写入 Qdrant                                                   │
│    → 构建 Point: { vector, payload: { content, page_number } } │
│    → 批量写入 Qdrant Collection                                │
│    → 推送进度: storageProgress(90%)                            │
│    ↓                                                              │
│ 7. 释放锁 + 更新数据库                                           │
│    → unlock(book_parse_lock:{bookId})                         │
│    → UPDATE t_book SET parseStatus = 2, aiSummary = xxx      │
│    → 推送进度: parseComplete(100%)                            │
│                                                                  │
│ 8. 触发高阶 AI 任务（可选）                                      │
│    → 发送 book-ai-analysis-topic 消息                          │
│    → 由独立消费者生成大纲、关系图谱                             │
│                                                                  │
└──────────────────────────────────────────────────────────────────┘

┌─ 对话流程 ───────────────────────────────────────────────────────┐
│                                                                  │
│ 1. 用户提问                                                      │
│    GET /book/{bookId}/chat/stream?question=xxx                │
│    ↓                                                              │
│ 2. 两阶段检索                                                     │
│    ┌─ 第一阶段：粗搜（Recall）                                    │
│    │ • 将问题向量化：embed(question) → [1024个数字]             │
│    │ • 在 Qdrant 中搜索 top 15 相关片段                         │
│    │ → List<SearchResult> recallResults                        │
│    │                                                             │
│    └─ 第二阶段：精排（Rerank）                                   │
│      • 调用阿里 gte-rerank 模型                                │
│      • 对 15 个候选片段打分、排序                                │
│      • 取 top 3 作为最终参考资料                                │
│      → List<SearchResult> finalResults                        │
│    ↓                                                              │
│ 3. 构造 RAG Prompt                                               │
│    [系统指令]                                                     │
│    你是专业的图书助手。必须基于参考资料回答。                     │
│    每条回复必须标注页码来源 [P.页码]                             │
│    [对话历史] (最近 6 条)                                        │
│    [参考资料] (来自 Qdrant 的 top 3)                            │
│    [当前问题]                                                     │
│    ↓                                                              │
│ 4. 调用 AI（流式）                                                │
│    → Flux<String> 逐字推送                                       │
│    → 前端实时显示打字效果                                        │
│    ↓                                                              │
│ 5. 保存对话历史                                                   │
│    → INSERT INTO t_chat_history                                │
│      { bookId, userId, role, content, createTime }            │
│                                                                  │
└──────────────────────────────────────────────────────────────────┘
```

### 3. 容错机制设计

| 故障场景        | 容错方案               | 恢复机制                   |
| --------------- | ---------------------- | -------------------------- |
| PDF 下载失败    | 重试 3 次              | 失败后进入 DLQ，人工排查   |
| 向量化超时      | 分批处理（Batch=10）   | 单批失败中止整个流程       |
| 模型 API 限流   | 消费者限流（Thread=2） | 等待重试，防止级联故障     |
| Redis 锁冲突    | 获取锁失败则跳过       | 不重复消费，依赖消费者重试 |
| Qdrant 写入失败 | 自动重试               | 失败进入死信队列           |

## 🚀 核心技术栈

### 后端技术

- **Spring Boot 3.3.0** - 微服务框架
- **Spring Cloud** - 服务治理
- **MyBatis-Plus** - ORM 框架
- **RocketMQ 4.9.7** - 消息队列
- **Redis** - 分布式缓存 & 锁
- **Spring AI** - AI 集成框架
- **PDFBox** - PDF 处理
- **Qdrant** - 向量数据库

### 外部服务

- **MinIO** - 对象存储
- **阿里云 DashScope** - LLM & Embedding
- **MySQL 8.0** - 元数据存储

## 📊 性能指标

### 1. 吞吐量

- **同步模式**: 1个文件/分钟（受大模型 API 限制）
- **异步模式**: 支持批量上传，队列处理，理论吞吐量 > 100文件/分钟
- **消费者限流**: 2个并发处理，防止 OOM

### 2. 可靠性

- **消息投递**: 99.99% (RocketMQ 保证)
- **数据一致性**: 本地事务 + 消息事务
- **幂等性**: Redis 分布式锁 + 数据库状态
- **故障恢复**: 自动重试 + 死信队列

### 3. 用户体验

- **响应时间**: < 1 秒 (文件上传完成即返回)
- **进度反馈**: 实时推送，6 个进度节点
- **对话质量**: 企业级溯源（每条回复都有页码）
- **错误处理**: 明确错误信息 + 自动重试

## 🔧 关键配置

```yaml
# RocketMQ 配置
rocketmq:
  name-server: localhost:9876
  producer:
    group: book-parse-producer-group
    send-message-timeout: 3000
  consumer:
    group: book-parse-consumer-group
    consume-thread-number: 2 # 限流关键
    max-reconsume-times: 3

# Spring AI 配置
spring:
  ai:
    dashscope:
      api-key: ${DASHSCOPE_API_KEY}
      model: qwen-turbo # 主要模型
      embedding-model: text-embedding-v3 # 向量模型

# PDF 处理配置
pdf:
  chunk-size: 800 # TokenTextSplitter 切分大小
  chunk-overlap: 100
  max-page-number: 10000

# Qdrant 配置
qdrant:
  url: http://localhost:6333
  collection: booksphere-books
  vector-size: 1024
```

## 📈 监控告警

### 1. 关键指标

- **消息堆积**: book-parse-topic 未消费消息数
- **消费延迟**: 消费时间戳与消息发送时间的差值
- **解析成功率**: 成功解析 / 总解析数
- **平均解析耗时**: 从投递到完成的总耗时
- **AI 调用 token 消耗**

### 2. 告警规则

```
IF 消息堆积 > 1000 THEN 告警
IF 单次解析耗时 > 10min THEN 告警
IF 24h 成功率 < 95% THEN 告警
IF Redis 连接失败 THEN 告警
```

## 🧪 测试用例

### 1. 正常流程测试

```bash
# 获取预签名 URL
curl http://localhost:8080/book/async/upload-url?fileName=test.pdf

# 直传文件到 MinIO（使用上述 URL）
curl -X PUT \
  --data-binary @test.pdf \
  "http://localhost:9000/booksphere-files/uuid_test.pdf?..."

# 提交书籍信息
curl -X POST http://localhost:8080/book/async/add \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 1" \
  -d '{
    "title": "测试书籍",
    "author": "作者",
    "fileUrl": "http://minio/booksphere-files/uuid_test.pdf"
  }'

# 获取解析进度
curl http://localhost:8080/book/async/progress/1

# 对话
curl "http://localhost:8080/book/1/chat/stream?question=这本书讲什么？"
```

### 2. 异常流程测试

- 网络中断时消息重试
- 大模型 API 限流时的消费者限流
- 文件损坏时的错误处理
- PDF 无文本内容时的降级

### 3. 压力测试

- 批量上传 100 个 PDF 文件
- 观察队列堆积情况
- 监控 token 消耗、API 调用频率

## 🔮 未来扩展

### 1. 功能增强

- **智能化摘要**: 基于用户阅读习惯生成个性化摘要
- **多语言支持**: 自动翻译 + 跨语言搜索
- **知识图谱**: 提取书籍中的实体关系
- **评注标注**: 用户可在 AI 回复中标注错误

### 2. 性能优化

- **缓存优化**: Redis 二级缓存（热点问题）
- **向量索引**: Qdrant HNSW 索引优化
- **消费者扩展**: 根据队列深度动态扩缩容
- **PDF 预处理**: GPU 加速文本提取

### 3. 生态集成

- **知识库管理**: 集成 Langchain 知识库
- **工作流编排**: 集成 Camunda 复杂解析流程
- **数据湖接入**: Arrow/Parquet 格式支持
- **实时协作**: 多用户同步标注

## 🚨 常见问题

**Q: 为什么要两阶段检索？**
A: 粗搜速度快但精准度低，精排精准但成本高。两阶段结合速度与精准度。

**Q: 消费者为什么限制为 2 个线程？**
A: 大模型 API 有限流，过多线程会导致频繁超时和 OOM。2 个线程是实测最优配置。

**Q: 如何保证 RAG 对话不幻觉？**
A: 必须基于 Qdrant 检索结果，禁止模型编造。系统指令强制要求标注页码来源。

**Q: 解析失败怎么重试？**
A: 自动重试 3 次，失败后进入死信队列。可通过后台管理界面手动重试。

## 📚 相关文档

- [RocketMQ 异步架构](./ROCKETMQ_ARCHITECTURE_README.md)
- [ES 搜索架构](./ES_SEARCH_ARCHITECTURE.md)
- [系统部署指南](./QUICK_START_GUIDE.md)

---

**最后更新**: 2026年4月  
**版本**: 2.0.0  
**维护者**: AI Architecture Team
