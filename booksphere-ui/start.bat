@echo off
chcp 65001 >nul
echo 🚀 启动 BookSphere 前端项目...

echo 📦 检查 Node.js 版本...
node --version >nul 2>&1
if %errorlevel% neq 0 (
    echo ❌ Node.js 未安装
    echo 请从 https://nodejs.org/ 下载并安装 Node.js
    pause
    exit /b 1
)

for /f "tokens=1 delims=." %%i in ('node --version') do set node_version=%%i
set node_version=%node_version:~1%
if %node_version% lss 16 (
    echo ❌ 需要 Node.js 16 或更高版本，当前版本: %node_version%
    echo 请从 https://nodejs.org/ 下载最新版本
    pause
    exit /b 1
)
echo ✅ Node.js 版本: %node_version%

echo 📦 检查 npm 版本...
npm --version >nul 2>&1
if %errorlevel% neq 0 (
    echo ❌ npm 未安装
    pause
    exit /b 1
)
for /f %%i in ('npm --version') do set npm_version=%%i
echo ✅ npm 版本: %npm_version%

echo 📦 安装依赖...
if exist package-lock.json (
    npm ci
) else (
    npm install
)

if %errorlevel% neq 0 (
    echo ❌ 依赖安装失败
    pause
    exit /b 1
)
echo ✅ 依赖安装完成

echo 🚀 启动开发服务器...
echo 📱 前端地址: http://localhost:5173
echo 🔗 后端代理: http://localhost:8081
echo 📝 请确保后端服务已启动
echo 🔄 按 Ctrl+C 停止服务

npm run dev