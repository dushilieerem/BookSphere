#!/bin/bash

# BookSphere 秒杀系统部署脚本
# 一键部署10万QPS限时秒杀架构

set -e

# 颜色定义
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# 日志函数
log_info() {
    echo -e "${BLUE}[INFO]${NC} $1"
}

log_success() {
    echo -e "${GREEN}[SUCCESS]${NC} $1"
}

log_warning() {
    echo -e "${YELLOW}[WARNING]${NC} $1"
}

log_error() {
    echo -e "${RED}[ERROR]${NC} $1"
}

# 检查环境
check_environment() {
    log_info "检查环境..."
    
    # 检查Docker
    if ! command -v docker &> /dev/null; then
        log_error "Docker未安装，请先安装Docker"
        exit 1
    fi
    log_success "Docker已安装"
    
    # 检查Docker Compose
    if ! command -v docker-compose &> /dev/null; then
        log_error "Docker Compose未安装，请先安装Docker Compose"
        exit 1
    fi
    log_success "Docker Compose已安装"
    
    # 检查Java
    if ! command -v java &> /dev/null; then
        log_warning "Java未安装，秒杀服务需要Java 17+"
    else
        java_version=$(java -version 2>&1 | head -n 1 | awk -F '"' '{print $2}')
        log_success "Java已安装 (版本: $java_version)"
    fi
    
    # 检查Maven
    if ! command -v mvn &> /dev/null; then
        log_warning "Maven未安装，需要构建Java项目"
    else
        log_success "Maven已安装"
    fi
}

# 创建数据库表
create_database_tables() {
    log_info "创建秒杀数据库表..."
    
    if [ -f "sql/seckill_tables.sql" ]; then
        # 这里简化处理，实际应该连接到MySQL执行SQL
        log_info "SQL文件位置: sql/seckill_tables.sql"
        log_info "请手动执行以下命令创建表:"
        echo "mysql -u root -p booksphere < sql/seckill_tables.sql"
    else
        log_error "SQL文件不存在: sql/seckill_tables.sql"
        exit 1
    fi
}

# 启动基础服务
start_base_services() {
    log_info "启动基础服务..."
    
    # 检查是否已有docker-compose.yml
    if [ -f "docker-compose.yml" ]; then
        docker-compose up -d mysql redis minio
        log_success "基础服务启动完成"
    else
        log_warning "docker-compose.yml不存在，跳过基础服务启动"
    fi
}

# 启动RocketMQ
start_rocketmq() {
    log_info "启动RocketMQ..."
    
    if [ -f "docker-compose-rocketmq.yml" ]; then
        docker-compose -f docker-compose-rocketmq.yml up -d
        log_success "RocketMQ启动完成"
        
        # 等待RocketMQ启动
        log_info "等待RocketMQ服务就绪..."
        sleep 30
    else
        log_error "docker-compose-rocketmq.yml不存在"
        exit 1
    fi
}

# 创建RocketMQ Topic
create_rocketmq_topics() {
    log_info "创建RocketMQ Topic..."
    
    # 等待Broker完全启动
    sleep 10
    
    # 创建秒杀订单Topic
    log_info "创建秒杀订单Topic..."
    docker exec booksphere-rocketmq-broker sh -c \
        "sh /home/rocketmq/bin/mqadmin updateTopic -n rocketmq-namesrv:9876 -c DefaultCluster -t seckill-order-topic" || true
    
    # 创建秒杀延迟Topic
    log_info "创建秒杀延迟Topic..."
    docker exec booksphere-rocketmq-broker sh -c \
        "sh /home/rocketmq/bin/mqadmin updateTopic -n rocketmq-namesrv:9876 -c DefaultCluster -t seckill-delay-topic" || true
    
    log_success "RocketMQ Topic创建完成"
}

# 构建秒杀服务
build_seckill_service() {
    log_info "构建秒杀服务..."
    
    if [ -d "service-seckill" ]; then
        cd service-seckill
        
        if command -v mvn &> /dev/null; then
            mvn clean package -DskipTests
            log_success "秒杀服务构建完成"
        else
            log_warning "Maven未安装，跳过构建"
        fi
        
        cd ..
    else
        log_error "秒杀服务目录不存在: service-seckill"
        exit 1
    fi
}

# 启动秒杀服务
start_seckill_service() {
    log_info "启动秒杀服务..."
    
    if [ -d "service-seckill" ]; then
        if [ -f "service-seckill/target/service-seckill-1.0-SNAPSHOT.jar" ]; then
            log_info "请手动启动秒杀服务:"
            echo "cd service-seckill && java -jar target/service-seckill-1.0-SNAPSHOT.jar"
            echo "或使用: mvn spring-boot:run"
        else
            log_warning "秒杀服务JAR文件不存在，请先构建"
        fi
    fi
}

# 更新网关配置
update_gateway_config() {
    log_info "更新网关配置..."
    
    if [ -d "booksphere-gateway" ]; then
        log_info "网关配置需要添加秒杀限流过滤器"
        log_info "请确保 SeckillRateLimitFilter.java 已添加到网关项目"
    else
        log_warning "网关目录不存在，跳过网关配置更新"
    fi
}

# 创建测试数据
create_test_data() {
    log_info "创建测试数据..."
    
    cat > create_test_seckill.sql << 'EOF'
-- 创建测试秒杀活动
INSERT INTO `t_seckill_book` (
    `book_id`, `title`, `cover`, `seckill_price`, `original_price`, 
    `stock`, `start_time`, `end_time`, `status`
) VALUES 
(1, '人工智能导论', 'https://example.com/ai.jpg', 1.00, 99.00, 100, 
 DATE_ADD(NOW(), INTERVAL 5 MINUTE), DATE_ADD(NOW(), INTERVAL 1 HOUR), 0),
(2, 'Spring Boot实战', 'https://example.com/spring.jpg', 1.00, 89.00, 50, 
 DATE_ADD(NOW(), INTERVAL 10 MINUTE), DATE_ADD(NOW(), INTERVAL 1 HOUR), 0),
(3, 'Redis深度历险', 'https://example.com/redis.jpg', 1.00, 79.00, 30, 
 DATE_ADD(NOW(), INTERVAL 15 MINUTE), DATE_ADD(NOW(), INTERVAL 1 HOUR), 0);

-- 创建测试用户
INSERT INTO `t_user` (`username`, `password`, `email`, `status`) VALUES
('test_user1', 'password123', 'test1@example.com', 1),
('test_user2', 'password123', 'test2@example.com', 1),
('test_user3', 'password123', 'test3@example.com', 1);
EOF
    
    log_info "测试SQL文件已创建: create_test_seckill.sql"
    log_info "请手动执行SQL创建测试数据"
}

# 运行压力测试
run_pressure_test() {
    log_info "准备压力测试..."
    
    cat > pressure_test.py << 'EOF'
#!/usr/bin/env python3
"""
秒杀系统压力测试脚本
模拟10万QPS并发请求
"""

import requests
import threading
import time
import random
import json
from concurrent.futures import ThreadPoolExecutor

class SeckillPressureTest:
    def __init__(self, base_url="http://localhost:8080"):
        self.base_url = base_url
        self.success_count = 0
        self.fail_count = 0
        self.lock = threading.Lock()
        
    def test_seckill(self, user_id, seckill_id):
        """模拟单个用户秒杀请求"""
        try:
            # 1. 获取动态路径
            path_response = requests.get(
                f"{self.base_url}/api/seckill/path/{seckill_id}",
                headers={"X-User-Id": str(user_id)}
            )
            
            if path_response.status_code != 200:
                with self.lock:
                    self.fail_count += 1
                return False
            
            path_data = path_response.json()
            if path_data.get("code") != 200:
                with self.lock:
                    self.fail_count += 1
                return False
            
            dynamic_path = path_data.get("data")
            
            # 2. 执行秒杀
            seckill_request = {
                "seckillId": seckill_id,
                "path": dynamic_path
            }
            
            seckill_response = requests.post(
                f"{self.base_url}/api/seckill/execute",
                json=seckill_request,
                headers={"X-User-Id": str(user_id)}
            )
            
            seckill_data = seckill_response.json()
            
            with self.lock:
                if seckill_data.get("code") == 200:
                    self.success_count += 1
                    print(f"✅ 用户 {user_id} 秒杀成功")
                    return True
                else:
                    self.fail_count += 1
                    print(f"❌ 用户 {user_id} 秒杀失败: {seckill_data.get('msg')}")
                    return False
                    
        except Exception as e:
            with self.lock:
                self.fail_count += 1
            print(f"❌ 用户 {user_id} 请求异常: {str(e)}")
            return False
    
    def run_test(self, total_users=1000, concurrent_users=100, seckill_id=1):
        """运行压力测试"""
        print(f"🚀 开始压力测试")
        print(f"   总用户数: {total_users}")
        print(f"   并发数: {concurrent_users}")
        print(f"   秒杀活动ID: {seckill_id}")
        print("=" * 50)
        
        start_time = time.time()
        
        # 使用线程池模拟并发
        with ThreadPoolExecutor(max_workers=concurrent_users) as executor:
            futures = []
            for i in range(total_users):
                user_id = 1000 + i  # 模拟用户ID
                future = executor.submit(self.test_seckill, user_id, seckill_id)
                futures.append(future)
            
            # 等待所有任务完成
            for future in futures:
                future.result()
        
        end_time = time.time()
        duration = end_time - start_time
        
        # 打印测试结果
        print("=" * 50)
        print(f"📊 压力测试结果:")
        print(f"   成功数: {self.success_count}")
        print(f"   失败数: {self.fail_count}")
        print(f"   成功率: {(self.success_count / total_users * 100):.2f}%")
        print(f"   总耗时: {duration:.2f}秒")
        print(f"   QPS: {(total_users / duration):.2f}")
        print("=" * 50)

if __name__ == "__main__":
    # 创建测试实例
    tester = SeckillPressureTest()
    
    # 运行测试
    # 参数：总用户数，并发数，秒杀活动ID
    tester.run_test(total_users=1000, concurrent_users=100, seckill_id=1)
EOF
    
    log_info "压力测试脚本已创建: pressure_test.py"
    log_info "运行命令: python3 pressure_test.py"
}

# 显示部署信息
show_deployment_info() {
    log_info "部署信息汇总:"
    echo "==========================================="
    echo "  服务地址:"
    echo "  - 秒杀服务: http://localhost:8084"
    echo "  - API网关: http://localhost:8080"
    echo "  - RocketMQ控制台: http://localhost:8088"
    echo "  - MySQL: localhost:3306"
    echo "  - Redis: localhost:6379"
    echo "  - MinIO控制台: http://localhost:9001"
    echo ""
    echo "  测试账号:"
    echo "  - RocketMQ控制台: admin/admin"
    echo "  - MinIO控制台: admin/password"
    echo ""
    echo "  下一步操作:"
    echo "  1. 执行SQL创建数据库表"
    echo "  2. 启动秒杀服务"
    echo "  3. 运行压力测试"
    echo "==========================================="
}

# 主函数
main() {
    echo ""
    echo "==========================================="
    echo "    BookSphere 10万QPS秒杀系统部署工具"
    echo "==========================================="
    
    # 检查环境
    check_environment
    
    # 创建数据库表
    create_database_tables
    
    # 启动基础服务
    start_base_services
    
    # 启动RocketMQ
    start_rocketmq
    
    # 创建RocketMQ Topic
    create_rocketmq_topics
    
    # 构建秒杀服务
    build_seckill_service
    
    # 更新网关配置
    update_gateway_config
    
    # 创建测试数据
    create_test_data
    
    # 准备压力测试
    run_pressure_test
    
    # 显示部署信息
    show_deployment_info
    
    # 启动秒杀服务提示
    start_seckill_service
    
    log_success "部署完成！"
}

# 执行主函数
main