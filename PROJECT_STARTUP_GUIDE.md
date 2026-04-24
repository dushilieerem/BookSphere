# BookSphere 项目启动指南

## 🚀 快速开始（5 分钟）

### 1️⃣ 环境准备

#### 系统要求

- **操作系统**: Linux / macOS / Windows
- **Java**: JDK 17+
- **Maven**: 3.8+
- **Node.js**: 16+
- **Docker**: 20.10+
- **Docker Compose**: 2.0+

#### 安装命令

```bash
# macOS (使用 Homebrew)
brew install java17 maven node docker

# Ubuntu/Debian
sudo apt-get install openjdk-17-jdk maven nodejs npm docker.io docker-compose

# 验证安装
java -version      # 应该显示 17.x.x
mvn -version       # 应该显示 3.8+
node -version      # 应该显示 16+
```

### 2️⃣ 克隆项目

```bash
# 克隆 BookSphere 项目
git clone https://github.com/your-org/BookSphere.git
cd BookSphere

# 查看项目结构
ls -la
# 输出:
# booksphere-common/
# booksphere-gateway/
# booksphere-ui/
# service-book/
# service-user/
# service-content/
# service-search/
# service-agent/
# service-reading-partner/
# docker-compose.yml
# pom.xml
```

### 3️⃣ 启动基础设施（Docker Compose）

```bash
# 启动所有基础服务（MySQL、Redis、RocketMQ、ES、MinIO、Qdrant）
docker-compose up -d

# 检查服务状态
docker-compose ps
# 输出:
# NAME                  STATUS
# mysql                 Up 2 minutes
# redis                 Up 2 minutes
# rocketmq-nameserver   Up 2 minutes
# rocketmq-broker       Up 2 minutes
# elasticsearch         Up 2 minutes
# minio                 Up 2 minutes
# qdrant                Up 2 minutes
```

### 4️⃣ 初始化数据库

```bash
# 进入 MySQL 容器
docker exec -it mysql mysql -u root -p123456

# 执行 SQL 初始化脚本
# 在 MySQL 命令行中执行:
source /docker-entrypoint-initdb.d/init.sql;
source /docker-entrypoint-initdb.d/seckill_tables.sql;
source /docker-entrypoint-initdb.d/canal_manager.sql;

# 验证数据库
SHOW DATABASES;
USE booksphere;
SHOW TABLES;
```

### 5️⃣ 编译后端项目

```bash
# 在项目根目录执行
mvn clean package -DskipTests

# 编译时间较长（3-5 分钟），包括:
# ✓ booksphere-common
# ✓ booksphere-gateway
# ✓ service-user
# ✓ service-book
# ✓ service-content
# ✓ service-search
# ✓ service-agent
# ✓ service-reading-partner
```

### 6️⃣ 启动后端微服务

#### 方式一：使用脚本（推荐）

```bash
# 给脚本执行权限
chmod +x deploy-and-test.sh

# 运行启动脚本
./deploy-and-test.sh

# 选择菜单项:
# 1) 启动 RocketMQ NameServer
# 2) 启动所有服务
# 3) 查看服务状态
# 4) 停止所有服务
```

#### 方式二：手动启动

```bash
# 终端 1: 启动网关 (Port: 8080)
cd booksphere-gateway
mvn spring-boot:run -Dspring-boot.run.arguments="--server.port=8080"

# 终端 2: 启动用户服务 (Port: 8083)
cd service-user
mvn spring-boot:run -Dspring-boot.run.arguments="--server.port=8083"

# 终端 3: 启动图书服务 (Port: 8081)
cd service-book
mvn spring-boot:run -Dspring-boot.run.arguments="--server.port=8081"

# 终端 4: 启动搜索服务 (Port: 8084)
cd service-search
mvn spring-boot:run -Dspring-boot.run.arguments="--server.port=8084"

# 其他服务类似...
```

### 7️⃣ 启动前端

```bash
# 进入前端目录
cd booksphere-ui

# 安装依赖
npm install

# 启动开发服务器
npm run dev

# 输出:
# ➜  BookSphere UI is running at:
# ➜  Local:   http://localhost:5173/
# ➜  Network: http://192.168.x.x:5173/
```

### 8️⃣ 验证系统正常运行

#### 访问各服务

| 服务            | 地址                  | 说明           |
| --------------- | --------------------- | -------------- |
| 前端应用        | http://localhost:5173 | Vue 3 UI       |
| API 网关        | http://localhost:8080 | 请求入口       |
| RocketMQ 控制台 | http://localhost:8088 | admin/admin    |
| MinIO 控制台    | http://localhost:9001 | admin/password |
| Elasticsearch   | http://localhost:9200 | 搜索引擎       |
| Qdrant          | http://localhost:6333 | 向量数据库     |
| MySQL           | localhost:3306        | root/123456    |

#### 测试 API

```bash
# 1. 用户注册
curl -X POST http://localhost:8080/user/register \
  -H "Content-Type: application/json" \
  -d '{
    "phone": "13800138000",
    "username": "testuser",
    "password": "Password123"
  }'

# 2. 用户登录
curl -X POST http://localhost:8080/user/login \
  -H "Content-Type: application/json" \
  -d '{
    "account": "13800138000",
    "password": "Password123"
  }'
# 获得 token 后，后续请求都需要添加:
# Authorization: Bearer {token}

# 3. 获取预签名上传 URL
curl http://localhost:8080/book/async/upload-url?fileName=test.pdf \
  -H "Authorization: Bearer {token}"

# 4. 上传文件到 MinIO 并提交书籍信息
curl -X POST http://localhost:8080/book/async/add \
  -H "Authorization: Bearer {token}" \
  -H "X-User-Id: 1" \
  -H "Content-Type: application/json" \
  -d '{
    "title": "AI 时代",
    "author": "张三",
    "fileUrl": "http://minio/booksphere-files/uuid_test.pdf"
  }'

# 5. 查看解析进度
curl http://localhost:8080/book/async/progress/1 \
  -H "Authorization: Bearer {token}"
```

## 🔧 开发环境配置

### IDE 配置（IntelliJ IDEA）

```
1. 打开项目
2. 配置 JDK:
   File → Project Structure → Project
   → SDK: JDK 17

3. 配置 Maven:
   File → Settings → Build, Execution → Maven
   → Maven Home: /usr/local/Cellar/maven/3.8.x

4. 配置 Java 编译:
   File → Settings → Build, Execution → Compiler
   → Java Compiler: 17
```

### 本地环境变量

```bash
# 创建 .env 文件
cat > .env << EOF
# MySQL
MYSQL_HOST=localhost
MYSQL_PORT=3306
MYSQL_USER=root
MYSQL_PASSWORD=123456

# Redis
REDIS_HOST=localhost
REDIS_PORT=6379

# RocketMQ
ROCKETMQ_NAMESERVER=localhost:9876

# 阿里云 API
DASHSCOPE_API_KEY=你的_API_KEY

# MinIO
MINIO_ENDPOINT=http://localhost:9000
MINIO_ACCESS_KEY=admin
MINIO_SECRET_KEY=password

# Qdrant
QDRANT_URL=http://localhost:6333
EOF
```

## 📊 系统架构验证

### 1. 验证微服务互联

```bash
# 检查网关是否能访问后端服务
curl -v http://localhost:8080/user/profile \
  -H "Authorization: Bearer {token}"

# 期望返回: 200 OK (用户信息)
```

### 2. 验证消息队列

```bash
# 登录 RocketMQ 控制台
# http://localhost:8088
# admin / admin
#
# 验证 Topic:
# • book-parse-topic
# • book-ai-analysis-topic
```

### 3. 验证数据库连接

```bash
# 在服务日志中查看
# ✓ Initializing connection pool: jdbc:mysql://localhost:3306/booksphere
# ✓ HikariPool-1 - Connection is alive
```

### 4. 验证 ES 连接

```bash
# 检查 ES 健康状态
curl http://localhost:9200/_cluster/health

# 期望输出:
# {
#   "cluster_name": "docker-cluster",
#   "status": "green",
#   "number_of_nodes": 1
# }
```

## 🚨 常见问题排查

### 问题 1: MySQL 连接超时

```
错误: Communications link failure
解决:
1. 检查 MySQL 容器是否运行: docker ps | grep mysql
2. 检查端口: docker port mysql
3. 重启容器: docker restart mysql
```

### 问题 2: RocketMQ NameServer 连接失败

```
错误: Name server response code: 34
解决:
1. 检查 NameServer: docker logs rocketmq-nameserver
2. 检查 Broker: docker logs rocketmq-broker
3. 确保都在 running 状态
```

### 问题 3: 前端 CORS 错误

```
错误: Access to XMLHttpRequest has been blocked by CORS policy
解决:
1. 检查网关 CORS 配置
2. 确保 Authorization header 在允许列表中
3. 前端 axios 已正确配置 withCredentials
```

### 问题 4: 文件上传到 MinIO 失败

```
错误: The access key ID you provided does not exist
解决:
1. 检查 MinIO 容器: docker ps | grep minio
2. 验证 AccessKey/SecretKey: docker logs minio
3. 默认: admin / password
```

## 📈 性能调优建议

### 1. 后端调优

```java
// Hikari 数据库连接池
spring.datasource.hikari.maximum-pool-size=20
spring.datasource.hikari.minimum-idle=5

// RocketMQ 消费者限流
consume-thread-number=2

// Redis 连接池
spring.redis.lettuce.pool.max-active=20
```

### 2. 前端调优

```javascript
// 路由懒加载
const Home = () => import('./views/Home.vue')
const BookShelf = () => import('./views/BookShelf.vue')

// 图片懒加载
<img v-lazy="bookCover" />

// 虚拟列表（大数据量）
<el-virtual-list height="400" item-size="50" :items="books">
```

### 3. 数据库调优

```sql
-- 创建必要的索引
ALTER TABLE t_book ADD INDEX idx_user_id (user_id);
ALTER TABLE t_book ADD INDEX idx_parse_status (parse_status);
ALTER TABLE t_content ADD INDEX idx_book_id (book_id);
```

## 🔄 持续部署

### 部署到生产环境

```bash
# 1. 构建 Docker 镜像
docker build -t booksphere-gateway:1.0.0 booksphere-gateway/
docker build -t service-book:1.0.0 service-book/
docker build -t service-user:1.0.0 service-user/

# 2. 推送到镜像仓库
docker push your-registry/booksphere-gateway:1.0.0

# 3. 部署到 Kubernetes
kubectl apply -f k8s/gateway-deployment.yaml
kubectl apply -f k8s/service-book-deployment.yaml
kubectl apply -f k8s/service-user-deployment.yaml
```

## 📚 相关文档

- [RocketMQ 异步架构](./ROCKETMQ_ARCHITECTURE_README.md)
- [ES 搜索架构](./ES_SEARCH_ARCHITECTURE.md)
- [Agent AI 架构](./BOOKMATE_AGENT_ARCHITECTURE.md)
- [秒杀架构](./SECKILL_ARCHITECTURE_DESIGN.md)
- [各模块架构详解](./SERVICE_BOOK_ARCHITECTURE.md)

---

**最后更新**: 2026年4月  
**版本**: 1.0.0
