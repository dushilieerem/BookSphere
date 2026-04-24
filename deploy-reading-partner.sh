#!/bin/bash

# BookSphere 阅读陪练 Agent 部署脚本
# 一键部署企业级深度阅读导师系统

set -e

echo "🚀 开始部署 BookSphere 阅读陪练 Agent 系统..."

# 颜色定义
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# 检查环境变量
echo -e "${YELLOW}📋 检查环境变量...${NC}"
if [ -z "$QWEN_MAX_API_KEY" ]; then
    echo -e "${RED}❌ 错误: QWEN_MAX_API_KEY 环境变量未设置${NC}"
    echo "请设置通义千问Max API密钥: export QWEN_MAX_API_KEY=your-api-key"
    exit 1
fi

if [ -z "$QWEN_TURBO_API_KEY" ]; then
    echo -e "${YELLOW}⚠️  警告: QWEN_TURBO_API_KEY 环境变量未设置，将使用默认值${NC}"
    export QWEN_TURBO_API_KEY=${QWEN_MAX_API_KEY}
fi
echo -e "${GREEN}✅ 环境变量检查通过${NC}"

# 检查Docker
echo -e "${YELLOW}🐳 检查Docker环境...${NC}"
if ! command -v docker &> /dev/null; then
    echo -e "${RED}❌ 错误: Docker未安装${NC}"
    exit 1
fi

if ! command -v docker-compose &> /dev/null; then
    echo -e "${RED}❌ 错误: Docker Compose未安装${NC}"
    exit 1
fi
echo -e "${GREEN}✅ Docker环境检查通过${NC}"

# 创建网络（如果不存在）
echo -e "${YELLOW}🌐 创建Docker网络...${NC}"
if ! docker network ls | grep -q "booksphere_default"; then
    docker network create booksphere_default
    echo -e "${GREEN}✅ 创建网络: booksphere_default${NC}"
else
    echo -e "${GREEN}✅ 网络已存在: booksphere_default${NC}"
fi

# 创建初始化脚本目录
echo -e "${YELLOW}📁 创建初始化脚本...${NC}"
mkdir -p init-scripts

# 创建MySQL初始化脚本
cat > init-scripts/01-init.sql << 'EOF'
-- 创建用户阅读进度表
CREATE TABLE IF NOT EXISTS t_user_book_status (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    book_id BIGINT NOT NULL,
    current_read_page INT DEFAULT 1,
    total_pages INT DEFAULT 300,
    reading_status ENUM('reading', 'paused', 'completed', 'abandoned') DEFAULT 'reading',
    last_read_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    reading_duration_minutes INT DEFAULT 0,
    bookmarks JSON,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_user_book (user_id, book_id),
    INDEX idx_user_id (user_id),
    INDEX idx_book_id (book_id),
    INDEX idx_status (reading_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 插入测试数据
INSERT INTO t_user_book_status (user_id, book_id, current_read_page, total_pages, reading_status, reading_duration_minutes) VALUES
(1001, 1, 150, 300, 'reading', 480),
(1001, 2, 45, 200, 'reading', 120),
(1002, 1, 280, 300, 'completed', 600),
(1002, 3, 10, 400, 'reading', 30);

-- 创建阅读历史表
CREATE TABLE IF NOT EXISTS t_reading_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    book_id BIGINT NOT NULL,
    start_page INT NOT NULL,
    end_page INT NOT NULL,
    duration_minutes INT NOT NULL,
    reading_date DATE NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_user_book_date (user_id, book_id, reading_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
EOF

echo -e "${GREEN}✅ 初始化脚本创建完成${NC}"

# 构建Reading Partner服务
echo -e "${YELLOW}🔨 构建Reading Partner服务...${NC}"
cd service-reading-partner
mvn clean package -DskipTests
cd ..
echo -e "${GREEN}✅ Reading Partner服务构建完成${NC}"

# 启动基础设施
echo -e "${YELLOW}🚀 启动基础设施...${NC}"
docker-compose -f docker-compose-reading-partner.yml up -d

# 等待服务启动
echo -e "${YELLOW}⏳ 等待服务启动...${NC}"
sleep 15

# 检查服务状态
echo -e "${YELLOW}🔍 检查服务状态...${NC}"

# 检查Redis
if docker ps | grep -q "booksphere-redis-reading"; then
    echo -e "${GREEN}✅ Redis运行正常${NC}"
else
    echo -e "${RED}❌ Redis启动失败${NC}"
    exit 1
fi

# 检查Qdrant
if docker ps | grep -q "booksphere-qdrant-reading"; then
    echo -e "${GREEN}✅ Qdrant运行正常${NC}"
else
    echo -e "${RED}❌ Qdrant启动失败${NC}"
    exit 1
fi

# 检查Neo4j
if docker ps | grep -q "booksphere-neo4j"; then
    echo -e "${GREEN}✅ Neo4j运行正常${NC}"
else
    echo -e "${RED}❌ Neo4j启动失败${NC}"
    exit 1
fi

# 检查MySQL
if docker ps | grep -q "booksphere-mysql-reading"; then
    echo -e "${GREEN}✅ MySQL运行正常${NC}"
else
    echo -e "${RED}❌ MySQL启动失败${NC}"
    exit 1
fi

# 检查Reading Partner服务
if docker ps | grep -q "booksphere-service-reading-partner"; then
    echo -e "${GREEN}✅ Reading Partner服务运行正常${NC}"
else
    echo -e "${RED}❌ Reading Partner服务启动失败${NC}"
    exit 1
fi

# 测试API
echo -e "${YELLOW}🧪 测试API接口...${NC}"
sleep 10

# 测试健康检查
if curl -s http://localhost:8088/reading-partner-service/actuator/health | grep -q "UP"; then
    echo -e "${GREEN}✅ 健康检查通过${NC}"
else
    echo -e "${RED}❌ 健康检查失败${NC}"
    exit 1
fi

# 显示部署信息
echo -e "\n${GREEN}🎉 BookSphere 阅读陪练 Agent 部署完成！${NC}"
echo "=========================================="
echo "📊 服务信息:"
echo "------------------------------------------"
echo "🔗 Reading Partner API: http://localhost:8088/reading-partner-service"
echo "🔗 流式聊天接口: POST /reading-partner/stream-chat"
echo "🔗 健康检查: GET /reading-partner/health"
echo "🔗 Trace查询: GET /reading-partner/traces"
echo "------------------------------------------"
echo "🛠️  基础设施:"
echo "  Redis端口: 6381"
echo "  Qdrant控制台: http://localhost:6343/dashboard"
echo "  Neo4j浏览器: http://localhost:7474"
echo "  MySQL端口: 3307"
echo "------------------------------------------"
echo "⚙️  环境变量:"
echo "  QWEN_MAX_API_KEY: 已设置"
echo "  QWEN_TURBO_API_KEY: ${QWEN_TURBO_API_KEY:+已设置}"
echo "=========================================="
echo -e "${YELLOW}💡 提示: 使用以下命令查看日志:${NC}"
echo "  docker logs -f booksphere-service-reading-partner"
echo -e "${YELLOW}💡 提示: 使用以下命令停止服务:${NC}"
echo "  docker-compose -f docker-compose-reading-partner.yml down"
echo "=========================================="

# 创建测试脚本
cat > test-reading-partner.sh << 'EOF'
#!/bin/bash

echo "🧪 测试BookSphere阅读陪练接口..."

# 测试流式聊天接口
echo "测试流式聊天接口..."
curl -X POST "http://localhost:8088/reading-partner-service/reading-partner/stream-chat" \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 1001" \
  -H "X-Book-Id: 1" \
  -d '{
    "query": "三体中的智子是什么？",
    "bookId": 1,
    "sessionId": "test-session-001",
    "streaming": true,
    "spoilerProtection": true
  }' \
  --no-buffer

echo -e "\n\n测试健康检查..."
curl -X GET "http://localhost:8088/reading-partner-service/reading-partner/health"

echo -e "\n\n测试Trace查询..."
curl -X GET "http://localhost:8088/reading-partner-service/reading-partner/traces?userId=1001"

echo -e "\n✅ 测试完成"
EOF

chmod +x test-reading-partner.sh
echo -e "${GREEN}✅ 创建测试脚本: ./test-reading-partner.sh${NC}"

# 创建快速使用指南
cat > QUICK_START_READING_PARTNER.md << 'EOF'
# BookSphere 阅读陪练 Agent 快速使用指南

## 🚀 快速开始

### 1. 启动服务
```bash
# 设置API密钥
export QWEN_MAX_API_KEY=your-qwen-max-key
export QWEN_TURBO_API_KEY=your-qwen-turbo-key

# 部署服务
./deploy-reading-partner.sh
```

### 2. 测试接口
```bash
# 运行测试脚本
./test-reading-partner.sh
```

## 📖 核心功能

### 1. 流式聊天接口
```bash
curl -X POST "http://localhost:8088/reading-partner-service/reading-partner/stream-chat" \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 1001" \
  -H "X-Book-Id: 1" \
  -d '{
    "query": "你的问题",
    "bookId": 1,
    "streaming": true
  }' \
  --no-buffer
```

### 2. 健康检查
```bash
curl http://localhost:8088/reading-partner-service/actuator/health
```

### 3. 监控指标
```bash
# Prometheus指标
curl http://localhost:8088/reading-partner-service/actuator/prometheus

# 性能指标
curl http://localhost:8088/reading-partner-service/reading-partner/traces
```

## 🔧 配置说明

### 环境变量
- `QWEN_MAX_API_KEY`: 通义千问Max API密钥（必需）
- `QWEN_TURBO_API_KEY`: 通义千问Turbo API密钥（可选）

### 端口说明
- 8088: Reading Partner服务
- 6381: Redis
- 6343: Qdrant控制台
- 7474: Neo4j浏览器
- 3307: MySQL

## 🐛 故障排除

### 1. 服务启动失败
```bash
# 查看日志
docker logs booksphere-service-reading-partner

# 重启服务
docker-compose -f docker-compose-reading-partner.yml restart service-reading-partner
```

### 2. API调用失败
```bash
# 检查服务状态
curl http://localhost:8088/reading-partner-service/actuator/health

# 检查网络连接
docker network inspect booksphere_default
```

### 3. 数据库连接失败
```bash
# 检查MySQL
docker exec -it booksphere-mysql-reading mysql -uroot -ppassword -e "SHOW DATABASES;"

# 检查Neo4j
curl http://localhost:7474
```

## 📈 监控与运维

### 1. 查看日志
```bash
# 实时日志
docker logs -f booksphere-service-reading-partner

# 错误日志
docker logs booksphere-service-reading-partner | grep ERROR

# 性能日志
docker logs booksphere-service-reading-partner | grep "duration"
```

### 2. 性能监控
```bash
# 查看容器资源使用
docker stats booksphere-service-reading-partner

# 查看API性能
curl http://localhost:8088/reading-partner-service/reading-partner/traces | jq .
```

### 3. 数据备份
```bash
# MySQL备份
docker exec booksphere-mysql-reading mysqldump -uroot -ppassword booksphere > backup.sql

# Redis备份
docker exec booksphere-redis-reading redis-cli SAVE
```

## 🔒 安全建议

### 1. 生产环境配置
- 使用强密码替换默认密码
- 启用SSL/TLS加密
- 配置防火墙规则
- 定期更新镜像

### 2. API安全
- 使用JWT Token认证
- 实施API限流
- 启用请求日志
- 监控异常访问

### 3. 数据安全
- 定期备份数据库
- 加密敏感数据
- 实施访问控制
- 审计数据访问

## 📞 支持与反馈

如有问题，请参考：
1. 查看服务日志
2. 检查健康状态
3. 查阅API文档
4. 联系技术支持

---

**开始使用BookSphere阅读陪练，享受深度阅读体验！** 📚✨
EOF

echo -e "${GREEN}✅ 创建快速使用指南: QUICK_START_READING_PARTNER.md${NC}"

echo -e "\n${GREEN}🚀 部署完成！现在可以开始使用BookSphere阅读陪练了！${NC}"
echo -e "${YELLOW}📚 提示：阅读陪练支持防剧透、多跳逻辑推理、情感共情等高级功能${NC}"