#!/bin/bash

# BookSphere Elasticsearch 全局搜索引擎部署脚本
# 一键部署ES搜索架构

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
        log_warning "Java未安装，搜索服务需要Java 17+"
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

# 启动基础服务
start_base_services() {
    log_info "启动基础服务..."
    
    if [ -f "docker-compose.yml" ]; then
        docker-compose up -d
        log_success "基础服务启动完成"
    else
        log_error "docker-compose.yml 文件不存在"
        exit 1
    fi
}

# 启动ES和Canal服务
start_es_services() {
    log_info "启动Elasticsearch和Canal服务..."
    
    if [ -f "docker-compose-es.yml" ]; then
        docker-compose -f docker-compose-es.yml up -d
        log_success "ES和Canal服务启动完成"
    else
        log_error "docker-compose-es.yml 文件不存在"
        exit 1
    fi
    
    # 等待服务启动
    log_info "等待服务就绪..."
    sleep 30
}

# 检查服务状态
check_services() {
    log_info "检查服务状态..."
    
    services=("elasticsearch" "kibana" "canal-server" "canal-admin")
    
    for service in "${services[@]}"; do
        if docker ps --format '{{.Names}}' | grep -q "^${service}$"; then
            log_success "${service} 运行中"
        else
            log_error "${service} 未运行"
        fi
    done
}

# 初始化Canal数据库
init_canal_database() {
    log_info "初始化Canal数据库..."
    
    if [ -f "sql/canal_manager.sql" ]; then
        log_info "请手动执行以下命令初始化Canal数据库:"
        echo "mysql -u root -p booksphere < sql/canal_manager.sql"
        echo ""
        log_info "或者使用以下命令:"
        echo "docker exec -i booksphere-mysql mysql -uroot -proot booksphere < sql/canal_manager.sql"
    else
        log_error "Canal SQL文件不存在: sql/canal_manager.sql"
        exit 1
    fi
}

# 构建搜索服务
build_search_service() {
    log_info "构建搜索服务..."
    
    if [ -d "service-search" ]; then
        cd service-search
        
        if command -v mvn &> /dev/null; then
            mvn clean package -DskipTests
            log_success "搜索服务构建完成"
        else
            log_warning "Maven未安装，跳过构建"
        fi
        
        cd ..
    else
        log_error "搜索服务目录不存在: service-search"
        exit 1
    fi
}

# 启动搜索服务
start_search_service() {
    log_info "启动搜索服务..."
    
    if [ -d "service-search" ]; then
        if [ -f "service-search/target/service-search-1.0-SNAPSHOT.jar" ]; then
            log_info "请手动启动搜索服务:"
            echo "cd service-search && java -jar target/service-search-1.0-SNAPSHOT.jar"
            echo "或使用: mvn spring-boot:run"
        else
            log_warning "搜索服务JAR文件不存在，请先构建"
        fi
    fi
}

# 创建ES索引
create_es_indices() {
    log_info "创建ES索引..."
    
    log_info "等待ES服务完全启动..."
    sleep 10
    
    # 检查ES健康状态
    if curl -s "http://localhost:9200/_cluster/health" | grep -q "green\|yellow"; then
        log_success "Elasticsearch健康状态正常"
    else
        log_error "Elasticsearch健康状态异常"
        return 1
    fi
    
    log_info "ES索引将在搜索服务启动时自动创建"
}

# 测试搜索功能
test_search_function() {
    log_info "测试搜索功能..."
    
    cat > test_search.py << 'EOF'
#!/usr/bin/env python3
"""
ES搜索功能测试脚本
"""

import requests
import json
import time

def test_global_search():
    """测试全局搜索"""
    print("🧪 测试全局搜索...")
    
    url = "http://localhost:8086/api/search/global"
    payload = {
        "keyword": "测试",
        "type": "all",
        "page": 0,
        "size": 10,
        "highlight": True
    }
    
    try:
        response = requests.post(url, json=payload, timeout=10)
        result = response.json()
        
        if response.status_code == 200:
            print(f"✅ 全局搜索成功: 找到 {result.get('total', 0)} 条结果")
            print(f"   耗时: {result.get('took', 0)}ms")
            return True
        else:
            print(f"❌ 全局搜索失败: HTTP {response.status_code}")
            print(f"   错误: {result.get('error', '未知错误')}")
            return False
            
    except Exception as e:
        print(f"❌ 全局搜索异常: {str(e)}")
        return False

def test_quick_search():
    """测试快速搜索"""
    print("🧪 测试快速搜索...")
    
    url = "http://localhost:8086/api/search/quick"
    params = {
        "keyword": "Spring",
        "type": "book",
        "page": 0,
        "size": 5
    }
    
    try:
        response = requests.get(url, params=params, timeout=10)
        result = response.json()
        
        if response.status_code == 200:
            print(f"✅ 快速搜索成功: 找到 {result.get('total', 0)} 条结果")
            return True
        else:
            print(f"❌ 快速搜索失败: HTTP {response.status_code}")
            return False
            
    except Exception as e:
        print(f"❌ 快速搜索异常: {str(e)}")
        return False

def test_admin_sync():
    """测试管理同步接口"""
    print("🧪 测试管理同步接口...")
    
    url = "http://localhost:8086/api/search/admin/sync/books/full"
    
    try:
        response = requests.post(url, timeout=30)
        result = response.json()
        
        if response.status_code == 200 and result.get('success'):
            print("✅ 全量同步接口测试成功")
            return True
        else:
            print(f"❌ 全量同步接口测试失败: {result.get('message', '未知错误')}")
            return False
            
    except Exception as e:
        print(f"❌ 全量同步接口异常: {str(e)}")
        return False

def test_health_check():
    """测试健康检查"""
    print("🧪 测试健康检查...")
    
    url = "http://localhost:8086/api/search/health"
    
    try:
        response = requests.get(url, timeout=5)
        
        if response.status_code == 200:
            print("✅ 健康检查成功")
            return True
        else:
            print(f"❌ 健康检查失败: HTTP {response.status_code}")
            return False
            
    except Exception as e:
        print(f"❌ 健康检查异常: {str(e)}")
        return False

def main():
    """主测试函数"""
    print("🚀 开始测试ES搜索功能")
    print("=" * 50)
    
    # 等待服务启动
    print("⏳ 等待搜索服务启动...")
    time.sleep(10)
    
    tests = [
        test_health_check,
        test_global_search,
        test_quick_search,
        test_admin_sync
    ]
    
    passed = 0
    total = len(tests)
    
    for test in tests:
        if test():
            passed += 1
        print()
    
    print("=" * 50)
    print(f"📊 测试结果: {passed}/{total} 通过")
    
    if passed == total:
        print("🎉 所有测试通过！")
        return 0
    else:
        print("⚠️  部分测试失败")
        return 1

if __name__ == "__main__":
    exit(main())
EOF
    
    chmod +x test_search.py
    log_info "测试脚本已创建: test_search.py"
    log_info "运行命令: python3 test_search.py"
}

# 显示部署信息
show_deployment_info() {
    log_info "部署信息汇总:"
    echo "==========================================="
    echo "  服务地址:"
    echo "  - 搜索服务: http://localhost:8086"
    echo "  - Elasticsearch: http://localhost:9200"
    echo "  - Kibana: http://localhost:5601"
    echo "  - Canal Admin: http://localhost:8089"
    echo "  - MySQL: localhost:3306"
    echo ""
    echo "  管理接口:"
    echo "  - 全局搜索: POST /api/search/global"
    echo "  - 快速搜索: GET /api/search/quick"
    echo "  - 全量同步: POST /api/search/admin/sync/all/full"
    echo "  - 健康检查: GET /api/search/health"
    echo ""
    echo "  下一步操作:"
    echo "  1. 初始化Canal数据库"
    echo "  2. 启动搜索服务"
    echo "  3. 运行全量同步"
    echo "  4. 测试搜索功能"
    echo "==========================================="
}

# 清理服务
cleanup_services() {
    log_info "清理服务..."
    
    read -p "确定要停止并清理所有服务吗？(y/n): " confirm
    
    if [[ $confirm == "y" || $confirm == "Y" ]]; then
        # 停止ES服务
        if [ -f "docker-compose-es.yml" ]; then
            docker-compose -f docker-compose-es.yml down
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

# 主函数
main() {
    echo ""
    echo "==========================================="
    echo "    BookSphere ES全局搜索引擎部署工具"
    echo "==========================================="
    
    # 检查环境
    check_environment
    
    # 启动基础服务
    start_base_services
    
    # 启动ES服务
    start_es_services
    
    # 检查服务状态
    check_services
    
    # 初始化Canal数据库
    init_canal_database
    
    # 创建ES索引
    create_es_indices
    
    # 构建搜索服务
    build_search_service
    
    # 准备测试
    test_search_function
    
    # 显示部署信息
    show_deployment_info
    
    # 启动搜索服务提示
    start_search_service
    
    log_success "部署完成！"
}

# 执行主函数
main