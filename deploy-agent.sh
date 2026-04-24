#!/bin/bash

# BookMate Agent 部署脚本
# 一键部署虚拟书友智能体系统

set -e

echo "🚀 开始部署 BookMate 虚拟书友 Agent 系统..."

# 颜色定义
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# 检查环境变量
echo -e "${YELLOW}📋 检查环境变量...${NC}"
if [ -z "$QWEN_API_KEY" ]; then
    echo -e "${RED}❌ 错误: QWEN_API_KEY 环境变量未设置${NC}"
    echo "请设置通义千问API密钥: export QWEN_API_KEY=your-api-key"
    exit 1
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

# 构建Agent服务
echo -e "${YELLOW}🔨 构建BookMate Agent服务...${NC}"
cd service-agent
mvn clean package -DskipTests
cd ..
echo -e "${GREEN}✅ Agent服务构建完成${NC}"

# 启动基础设施
echo -e "${YELLOW}🚀 启动基础设施...${NC}"
docker-compose -f docker-compose-agent.yml up -d

# 等待服务启动
echo -e "${YELLOW}⏳ 等待服务启动...${NC}"
sleep 10

# 检查服务状态
echo -e "${YELLOW}🔍 检查服务状态...${NC}"

# 检查Redis
if docker ps | grep -q "booksphere-redis-agent"; then
    echo -e "${GREEN}✅ Redis运行正常${NC}"
else
    echo -e "${RED}❌ Redis启动失败${NC}"
    exit 1
fi

# 检查Qdrant
if docker ps | grep -q "booksphere-qdrant"; then
    echo -e "${GREEN}✅ Qdrant运行正常${NC}"
else
    echo -e "${RED}❌ Qdrant启动失败${NC}"
    exit 1
fi

# 检查Agent服务
if docker ps | grep -q "booksphere-service-agent"; then
    echo -e "${GREEN}✅ BookMate Agent服务运行正常${NC}"
else
    echo -e "${RED}❌ BookMate Agent服务启动失败${NC}"
    exit 1
fi

# 测试API
echo -e "${YELLOW}🧪 测试API接口...${NC}"
sleep 5

# 测试健康检查
if curl -s http://localhost:8086/agent-service/actuator/health | grep -q "UP"; then
    echo -e "${GREEN}✅ 健康检查通过${NC}"
else
    echo -e "${RED}❌ 健康检查失败${NC}"
    exit 1
fi

# 显示部署信息
echo -e "\n${GREEN}🎉 BookMate 虚拟书友 Agent 部署完成！${NC}"
echo "=========================================="
echo "📊 服务信息:"
echo "------------------------------------------"
echo "🔗 BookMate Agent API: http://localhost:8086/agent-service"
echo "🔗 Agent管理界面: http://localhost:8087 (如果部署)"
echo "🔗 Qdrant控制台: http://localhost:6333/dashboard"
echo "🔗 Redis端口: 6380"
echo "------------------------------------------"
echo "📚 可用接口:"
echo "  POST /agent/chat - 用户聊天接口"
echo "  GET  /agent/history - 获取聊天历史"
echo "------------------------------------------"
echo "⚙️  环境变量:"
echo "  QWEN_API_KEY: 已设置"
echo "=========================================="
echo -e "${YELLOW}💡 提示: 使用以下命令查看日志:${NC}"
echo "  docker logs -f booksphere-service-agent"
echo -e "${YELLOW}💡 提示: 使用以下命令停止服务:${NC}"
echo "  docker-compose -f docker-compose-agent.yml down"
echo "=========================================="

# 创建测试脚本
cat > test-agent.sh << 'EOF'
#!/bin/bash

echo "🧪 测试BookMate Agent接口..."

# 测试聊天接口
echo "测试聊天接口..."
curl -X POST "http://localhost:8086/agent-service/agent/chat" \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 1001" \
  -d '{
    "message": "你好，最近有什么好书推荐吗？",
    "bookId": 1,
    "sessionId": "test-session-001"
  }'

echo -e "\n\n测试获取聊天历史..."
curl -X GET "http://localhost:8086/agent-service/agent/history" \
  -H "X-User-Id: 1001"

echo -e "\n✅ 测试完成"
EOF

chmod +x test-agent.sh
echo -e "${GREEN}✅ 创建测试脚本: ./test-agent.sh${NC}"

echo -e "\n${GREEN}🚀 部署完成！现在可以开始使用BookMate虚拟书友了！${NC}"