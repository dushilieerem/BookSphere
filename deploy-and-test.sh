#!/bin/bash

# BookSphere RocketMQ 异步解析架构部署与测试脚本
# 作者: AI助手
# 描述: 一键部署和测试完整的异步解析架构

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

# 检查Docker是否安装
check_docker() {
    if ! command -v docker &> /dev/null; then
        log_error "Docker未安装，请先安装Docker"
        exit 1
    fi
    log_success "Docker已安装"
}

# 检查Docker Compose是否安装
check_docker_compose() {
    if ! command -v docker-compose &> /dev/null; then
        log_error "Docker Compose未安装，请先安装Docker Compose"
        exit 1
    fi
    log_success "Docker Compose已安装"
}

# 启动基础服务
start_base_services() {
    log_info "启动基础服务 (MySQL, Redis, MinIO, Qdrant)..."
    
    if [ -f "docker-compose.yml" ]; then
        docker-compose up -d
        log_success "基础服务启动完成"
    else
        log_error "docker-compose.yml 文件不存在"
        exit 1
    fi
}

# 启动RocketMQ服务
start_rocketmq() {
    log_info "启动RocketMQ服务..."
    
    if [ -f "docker-compose-rocketmq.yml" ]; then
        docker-compose -f docker-compose-rocketmq.yml up -d
        log_success "RocketMQ服务启动完成"
    else
        log_error "docker-compose-rocketmq.yml 文件不存在"
        exit 1
    fi
    
    # 等待RocketMQ启动
    log_info "等待RocketMQ服务就绪..."
    sleep 30
}

# 检查服务状态
check_services() {
    log_info "检查服务状态..."
    
    services=("mysql" "redis" "minio" "qdrant" "rocketmq-namesrv" "rocketmq-broker" "rocketmq-console")
    
    for service in "${services[@]}"; do
        if docker ps --format '{{.Names}}' | grep -q "^${service}$"; then
            log_success "${service} 运行中"
        else
            log_error "${service} 未运行"
        fi
    done
}

# 创建RocketMQ Topic
create_rocketmq_topics() {
    log_info "创建RocketMQ Topic..."
    
    # 等待Broker完全启动
    sleep 10
    
    # 创建书籍解析Topic
    docker exec booksphere-rocketmq-broker sh -c \
        "sh /home/rocketmq/bin/mqadmin updateTopic -n rocketmq-namesrv:9876 -c DefaultCluster -t book-parse-topic"
    
    # 创建AI分析Topic
    docker exec booksphere-rocketmq-broker sh -c \
        "sh /home/rocketmq/bin/mqadmin updateTopic -n rocketmq-namesrv:9876 -c DefaultCluster -t book-ai-analysis-topic"
    
    log_success "RocketMQ Topic创建完成"
}

# 构建和启动微服务
build_and_start_microservices() {
    log_info "构建和启动微服务..."
    
    # 构建公共模块
    log_info "构建 booksphere-common..."
    cd booksphere-common
    mvn clean install -DskipTests
    cd ..
    
    # 构建服务模块
    services=("service-book" "service-user" "service-content" "booksphere-gateway")
    
    for service in "${services[@]}"; do
        log_info "构建 ${service}..."
        cd "${service}"
        mvn clean package -DskipTests
        cd ..
    done
    
    log_success "微服务构建完成"
}

# 启动微服务
start_microservices() {
    log_info "启动微服务..."
    
    # 这里简化处理，实际应该使用docker-compose或k8s部署
    # 开发环境可以直接运行Spring Boot应用
    
    log_warning "请手动启动以下服务："
    echo "1. booksphere-gateway (端口: 8080)"
    echo "2. service-user (端口: 8083)"
    echo "3. service-book (端口: 8081)"
    echo "4. service-content (端口: 8082)"
    echo ""
    echo "启动命令示例："
    echo "cd service-book && mvn spring-boot:run"
}

# 测试异步上传API
test_async_api() {
    log_info "测试异步上传API..."
    
    # 等待服务启动
    sleep 10
    
    # 测试获取预签名URL
    log_info "测试获取预签名URL..."
    curl -X GET "http://localhost:8080/api/book/async/upload-url?fileName=test.pdf" \
         -H "Authorization: Bearer YOUR_JWT_TOKEN" \
         -H "Content-Type: application/json" || true
    
    echo ""
    
    # 测试异步添加书籍
    log_info "测试异步添加书籍..."
    curl -X POST "http://localhost:8080/api/book/async/add" \
         -H "Authorization: Bearer YOUR_JWT_TOKEN" \
         -H "X-User-Id: 1" \
         -H "Content-Type: application/json" \
         -d '{
               "title": "测试书籍",
               "author": "测试作者",
               "category": "测试分类",
               "fileUrl": "http://127.0.0.1:9000/booksphere-files/test.pdf"
             }' || true
    
    echo ""
}

# 查看RocketMQ控制台
show_rocketmq_console() {
    log_info "RocketMQ控制台地址: http://localhost:8088"
    log_info "默认账号: admin"
    log_info "默认密码: admin"
}

# 查看服务日志
show_service_logs() {
    log_info "查看服务日志..."
    
    echo "选择要查看的服务："
    echo "1. RocketMQ NameServer"
    echo "2. RocketMQ Broker"
    echo "3. RocketMQ Console"
    echo "4. MySQL"
    echo "5. Redis"
    echo "6. MinIO"
    echo "7. Qdrant"
    echo "8. 所有服务"
    echo "0. 退出"
    
    read -p "请输入选择: " choice
    
    case $choice in
        1) docker logs -f booksphere-rocketmq-namesrv ;;
        2) docker logs -f booksphere-rocketmq-broker ;;
        3) docker logs -f booksphere-rocketmq-console ;;
        4) docker logs -f booksphere-mysql ;;
        5) docker logs -f booksphere-redis ;;
        6) docker logs -f booksphere-minio ;;
        7) docker logs -f booksphere-qdrant ;;
        8) docker-compose logs -f ;;
        0) exit 0 ;;
        *) log_error "无效选择" ;;
    esac
}

# 清理服务
cleanup_services() {
    log_info "清理服务..."
    
    read -p "确定要停止并清理所有服务吗？(y/n): " confirm
    
    if [[ $confirm == "y" || $confirm == "Y" ]]; then
        # 停止RocketMQ服务
        if [ -f "docker-compose-rocketmq.yml" ]; then
            docker-compose -f docker-compose-rocketmq.yml down
        fi
        
        # 停止基础服务
        if [ -f "docker-compose.yml" ]; then
            docker-compose down
        fi
        
        # 清理数据卷（可选）
        read -p "是否删除数据卷？(y/n): " delete_volumes
        if [[ $delete_volumes == "y" || $delete_volumes == "Y" ]]; then
            docker volume prune -f
        fi
        
        log_success "服务清理完成"
    else
        log_info "取消清理"
    fi
}

# 主菜单
main_menu() {
    while true; do
        echo ""
        echo "========================================="
        echo "    BookSphere 异步解析架构管理工具"
        echo "========================================="
        echo "1. 检查环境"
        echo "2. 启动所有服务"
        echo "3. 检查服务状态"
        echo "4. 测试API"
        echo "5. 查看RocketMQ控制台"
        echo "6. 查看服务日志"
        echo "7. 清理服务"
        echo "8. 构建微服务"
        echo "0. 退出"
        echo "========================================="
        
        read -p "请输入选择: " choice
        
        case $choice in
            1)
                check_docker
                check_docker_compose
                ;;
            2)
                start_base_services
                start_rocketmq
                create_rocketmq_topics
                check_services
                ;;
            3)
                check_services
                ;;
            4)
                test_async_api
                ;;
            5)
                show_rocketmq_console
                ;;
            6)
                show_service_logs
                ;;
            7)
                cleanup_services
                ;;
            8)
                build_and_start_microservices
                start_microservices
                ;;
            0)
                log_info "退出管理工具"
                exit 0
                ;;
            *)
                log_error "无效选择"
                ;;
        esac
        
        read -p "按回车键继续..."
    done
}

# 执行主菜单
main_menu