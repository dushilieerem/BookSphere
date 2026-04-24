#!/bin/bash

# BookSphere 前端启动脚本
# 适用于 Linux/macOS 系统

echo "🚀 启动 BookSphere 前端项目..."

# 检查 Node.js 版本
echo "📦 检查 Node.js 版本..."
node_version=$(node -v | cut -d'v' -f2 | cut -d'.' -f1)
if [ "$node_version" -lt 16 ]; then
    echo "❌ 需要 Node.js 16 或更高版本，当前版本: $(node -v)"
    echo "请从 https://nodejs.org/ 下载最新版本"
    exit 1
fi
echo "✅ Node.js 版本: $(node -v)"

# 检查 npm 版本
echo "📦 检查 npm 版本..."
npm_version=$(npm -v)
echo "✅ npm 版本: $npm_version"

# 安装依赖
echo "📦 安装依赖..."
if [ -f "package-lock.json" ]; then
    npm ci
else
    npm install
fi

if [ $? -ne 0 ]; then
    echo "❌ 依赖安装失败"
    exit 1
fi
echo "✅ 依赖安装完成"

# 启动开发服务器
echo "🚀 启动开发服务器..."
echo "📱 前端地址: http://localhost:5173"
echo "🔗 后端代理: http://localhost:8081"
echo "📝 请确保后端服务已启动"
echo "🔄 按 Ctrl+C 停止服务"

npm run dev