# BookMate 虚拟书友 Agent 快速启动指南

## 🚀 5分钟快速启动

### 步骤1: 环境准备
```bash
# 1. 安装Docker和Docker Compose
# 2. 设置API密钥
export QWEN_API_KEY=your-qwen-api-key
```

### 步骤2: 一键部署
```bash
# 给予执行权限
chmod +x deploy-agent.sh

# 执行部署脚本
./deploy-agent.sh
```

### 步骤3: 验证部署
```bash
# 运行测试脚本
chmod +x test-agent.sh
./test-agent.sh
```

## 📁 项目结构

```
service-agent/
├── src/main/java/com/booksphere/agent/
│   ├── controller/          # 交互层：HTTP API控制器
│   ├── service/             # 规划层：核心大脑服务
│   │   ├── AgentOrchestrationService.java  # 主编排服务
│   │   ├── IceBreakerAgent.java           # 破冰搭讪Agent
│   │   ├── DeepDiscussionAgent.java       # 深度探讨Agent
│   │   └── MemoryService.java             # 记忆管理服务
│   ├── tool/                # 执行层：原子工具
│   │   ├── BookQueryTool.java     # 书籍查询工具
│   │   ├── VectorSearchTool.java  # 向量搜索工具
│   │   └── WebSocketPushTool.java # WebSocket推送工具
│   ├── event/               # 事件定义
│   ├── mq/                  # RocketMQ监听器
│   ├── config/              # 配置类
│   └── ServiceAgentApplication.java  # 主应用类
├── src/main/resources/
│   ├── application.yml      # 应用配置
│   └── bootstrap.yml        # 启动配置
├── Dockerfile               # 容器化配置
└── pom.xml                  # Maven配置
```

## 🔧 核心配置

### 1. 基础配置 (application.yml)
```yaml
server:
  port: 8086

spring:
  ai:
    alibaba:
      qwen:
        api-key: ${QWEN_API_KEY}
        chat:
          options:
            model: qwen-plus
            temperature: 0.7

bookmate:
  agent:
    icebreaker:
      daily-limit: 1      # 每天最多搭讪1次
    memory:
      short-term:
        max-rounds: 8     # 保留最近8轮对话
```

### 2. 环境变量
```bash
# 必需的环境变量
export QWEN_API_KEY=your-api-key

# 可选的环境变量
export SPRING_PROFILES_ACTIVE=dev
export REDIS_HOST=localhost
export QDRANT_HOST=localhost
```

## 📚 核心功能

### 1. 破冰搭讪
- **触发条件**: 用户读完一本书
- **频率控制**: 一天一次
- **自我反思**: 避免客服用语，保持自然
- **示例**: "刚看完《三体》呀！结尾太震撼了，你觉得呢？😄"

### 2. 深度讨论
- **上下文检索**: 基于向量搜索的历史对话
- **工具增强**: 书籍查询、知识检索
- **个性化**: 基于用户画像的定制回复

### 3. 记忆管理
- **短期记忆**: Redis滑动窗口（8轮对话）
- **长期记忆**: Qdrant向量存储（带权限过滤）
- **用户画像**: 动态兴趣标签和权重

## 🔌 API接口

### 快速测试
```bash
# 1. 用户聊天
curl -X POST "http://localhost:8086/agent-service/agent/chat" \
  -H "X-User-Id: 1001" \
  -H "Content-Type: application/json" \
  -d '{"message": "推荐一本好书", "bookId": 1}'

# 2. 获取历史
curl -X GET "http://localhost:8086/agent-service/agent/history" \
  -H "X-User-Id: 1001"

# 3. 健康检查
curl "http://localhost:8086/agent-service/actuator/health"
```

### WebSocket连接
```javascript
// 前端连接示例
const ws = new WebSocket('ws://localhost:8086/agent-service/ws/agent/1001');

ws.onmessage = (event) => {
  const message = JSON.parse(event.data);
  console.log('收到消息:', message);
};
```

## 🐳 容器管理

### 常用命令
```bash
# 查看服务状态
docker ps --filter "name=booksphere"

# 查看日志
docker logs -f booksphere-service-agent

# 重启服务
docker-compose -f docker-compose-agent.yml restart service-agent

# 停止服务
docker-compose -f docker-compose-agent.yml down

# 清理数据
docker-compose -f docker-compose-agent.yml down -v
```

### 服务端口
| 服务 | 端口 | 用途 |
|------|------|------|
| BookMate Agent | 8086 | API服务 |
| Redis | 6380 | 短期记忆存储 |
| Qdrant | 6333 | 向量数据库控制台 |
| Agent Dashboard | 8087 | 管理界面（可选） |

## 🔍 监控与调试

### 1. 健康检查
```
GET /agent-service/actuator/health
```

### 2. 指标监控
```
GET /agent-service/actuator/metrics
GET /agent-service/actuator/prometheus
```

### 3. 日志查看
```bash
# 查看实时日志
docker logs -f booksphere-service-agent --tail 100

# 查看错误日志
docker logs booksphere-service-agent | grep ERROR

# 查看特定用户的对话
docker logs booksphere-service-agent | grep "userId: 1001"
```

## 🐛 常见问题

### Q1: 部署失败，提示API密钥错误
```bash
# 解决方案：设置正确的API密钥
export QWEN_API_KEY=your-correct-api-key
./deploy-agent.sh
```

### Q2: Redis连接失败
```bash
# 解决方案：检查Redis服务
docker ps | grep redis
# 如果Redis未运行，重启服务
docker-compose -f docker-compose-agent.yml up -d redis-agent
```

### Q3: Qdrant连接失败
```bash
# 解决方案：检查Qdrant服务
curl http://localhost:6333/readyz
# 如果未就绪，等待或重启
docker-compose -f docker-compose-agent.yml restart qdrant
```

### Q4: 服务启动慢
```bash
# 解决方案：检查依赖服务
# 1. 确保Redis和Qdrant已就绪
# 2. 检查网络连接
# 3. 增加启动等待时间
```

## 🎯 开发指南

### 1. 本地开发
```bash
# 1. 启动依赖服务
docker-compose -f docker-compose-agent.yml up -d redis-agent qdrant

# 2. 本地运行Agent
cd service-agent
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

### 2. 添加新工具
```java
@Component
public class NewTool {
    @Description("工具描述，用于大模型理解")
    public String execute(@Param("参数描述") String param) {
        // 工具逻辑
        return "结果";
    }
}
```

### 3. 自定义事件
```java
// 1. 在AgentEvent.EventType中添加新事件类型
// 2. 在AgentEventListener中处理新事件
// 3. 在AgentOrchestrationService中实现处理逻辑
```

## 📈 性能优化

### 1. 缓存优化
```yaml
spring:
  data:
    redis:
      lettuce:
        pool:
          max-active: 20
          max-idle: 10
```

### 2. 线程池配置
```java
@Bean
public TaskExecutor taskExecutor() {
    ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
    executor.setCorePoolSize(10);
    executor.setMaxPoolSize(50);
    executor.setQueueCapacity(100);
    return executor;
}
```

### 3. 超时设置
```yaml
bookmate:
  agent:
    performance:
      timeout-seconds: 30
      max-retries: 3
```

## 🔒 安全配置

### 1. 生产环境安全
```yaml
spring:
  security:
    user:
      name: admin
      password: ${ADMIN_PASSWORD}
  
  ai:
    alibaba:
      qwen:
        api-key: ${QWEN_API_KEY}  # 使用环境变量
```

### 2. 网络隔离
```yaml
# docker-compose-agent.yml
networks:
  booksphere-network:
    internal: true  # 内部网络，不对外暴露
```

### 3. 数据加密
```java
// 敏感数据加密存储
public String encryptData(String data) {
    // 使用AES或RSA加密
    return encryptedData;
}
```

## 📞 获取帮助

### 文档资源
- [架构设计文档](./BOOKMATE_AGENT_ARCHITECTURE.md)
- [API接口文档](./BOOKMATE_AGENT_API.md)
- [部署脚本](./deploy-agent.sh)

### 问题反馈
1. 查看日志：`docker logs booksphere-service-agent`
2. 检查健康状态：`curl http://localhost:8086/agent-service/actuator/health`
3. 提交Issue：项目Issue页面

### 社区支持
- 技术讨论：开发者社区
- 问题解答：Stack Overflow
- 功能建议：GitHub Discussions

---

**快速启动完成！现在可以开始使用BookMate虚拟书友了！** 🎉

如果遇到问题，请参考详细文档或联系技术支持。