# BookSphere 前端项目

BookSphere 是一个智能阅读社交平台的前端项目，基于 Vue 3 + TypeScript + Element Plus 构建。

## 🚀 快速开始

### 环境要求
- Node.js 16+ 
- npm 或 yarn

### 安装依赖
```bash
npm install
# 或
yarn install
```

### 开发环境运行
```bash
npm run dev
# 或
yarn dev
```

开发服务器将在 http://localhost:5173 启动。

### 构建生产版本
```bash
npm run build
# 或
yarn build
```

构建产物将输出到 `dist` 目录。

## 📁 项目结构

```
booksphere-ui/
├── src/
│   ├── api/                    # API 接口封装
│   │   ├── index.ts           # axios 实例配置
│   │   └── modules/           # 各模块 API
│   │       ├── user.ts        # 用户相关 API
│   │       ├── book.ts        # 书籍相关 API
│   │       ├── post.ts        # 书评相关 API
│   │       ├── like.ts        # 点赞相关 API
│   │       ├── follow.ts      # 关注相关 API
│   │       ├── feed.ts        # Feed 流相关 API
│   │       ├── search.ts      # 搜索相关 API
│   │       └── seckill.ts     # 秒杀相关 API
│   ├── assets/                # 静态资源
│   ├── components/            # 公共组件
│   │   ├── BookUpload.vue     # 书籍上传组件
│   │   ├── AiChatDialog.vue   # AI 对话组件
│   │   ├── BookProgressWebSocket.vue # 进度 WebSocket
│   │   ├── PdfReader.vue      # PDF 阅读器组件
│   │   └── SeckillComponent.vue # 秒杀组件
│   ├── router/                # 路由配置
│   │   └── index.ts          # 路由定义
│   ├── views/                 # 页面组件
│   │   ├── Login.vue         # 登录页面
│   │   ├── Register.vue      # 注册页面
│   │   ├── Home.vue          # 首页
│   │   ├── Bookshelf.vue     # 书架页面
│   │   ├── Community.vue     # 社区页面
│   │   ├── Search.vue        # 搜索页面
│   │   ├── Seckill.vue       # 秒杀页面
│   │   └── ...               # 其他页面
│   ├── App.vue               # 根组件
│   └── main.ts              # 应用入口
├── public/                   # 公共资源
├── index.html               # HTML 模板
├── vite.config.ts           # Vite 配置
├── tsconfig.json            # TypeScript 配置
├── package.json             # 依赖配置
└── README.md               # 项目说明
```

## 🔧 技术栈

- **Vue 3** - 渐进式 JavaScript 框架
- **TypeScript** - 类型安全的 JavaScript 超集
- **Element Plus** - 基于 Vue 3 的组件库
- **Vite** - 下一代前端构建工具
- **Axios** - HTTP 客户端
- **Vue Router** - 路由管理
- **Marked** - Markdown 解析器
- **PDF.js** - PDF 阅读器

## 🌐 API 代理配置

前端通过 Vite 代理连接到后端服务，配置在 `vite.config.ts` 中：

```typescript
proxy: {
  '/api': {
    target: 'http://localhost:8081', // 后端地址
    changeOrigin: true,
    rewrite: (path) => path.replace(/^\/api/, ''),
  }
}
```

## 📱 功能模块

### 1. 用户系统
- 用户注册与登录
- JWT 认证
- 个人资料管理

### 2. 书籍管理
- PDF 文件上传
- 书籍列表展示
- 书籍详情查看
- AI 解析状态跟踪

### 3. AI 阅读助手
- 基于书籍内容的智能问答
- 流式响应（打字机效果）
- 页码溯源功能
- AI 辅助书评生成

### 4. 社交社区
- 书评发布与浏览
- 点赞与评论
- 用户关注系统
- Feed 流动态

### 5. 全局搜索
- 多类型搜索（书籍、书评、用户）
- 搜索建议
- 高级搜索过滤
- 搜索结果高亮

### 6. 限时秒杀
- 秒杀活动展示
- 倒计时功能
- 库存实时更新
- 高并发抢购

### 7. Feed 流
- 关注用户动态
- 热门内容推荐
- 实时更新
- 互动功能

## 🔐 认证机制

前端使用 JWT 进行用户认证：
1. 登录成功后后端返回 token
2. token 存储在 localStorage 中
3. 每次请求自动携带 token
4. 路由守卫验证登录状态

## 🎨 样式设计

- 使用 Element Plus 组件库
- 响应式设计，支持移动端
- 统一的配色方案
- 现代化的 UI 交互

## 📦 部署说明

### 开发环境
```bash
npm run dev
```

### 生产环境
1. 构建项目：
```bash
npm run build
```

2. 部署 `dist` 目录到 Web 服务器（如 Nginx）

3. Nginx 配置示例：
```nginx
server {
    listen 80;
    server_name your-domain.com;
    
    location / {
        root /path/to/dist;
        index index.html;
        try_files $uri $uri/ /index.html;
    }
    
    location /api {
        proxy_pass http://backend:8081;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
    }
}
```

## 🧪 开发指南

### 添加新页面
1. 在 `src/views/` 创建新的 Vue 组件
2. 在 `src/router/index.ts` 中添加路由配置
3. 在需要的地方添加导航链接

### 添加新 API
1. 在 `src/api/modules/` 创建新的 API 模块
2. 定义接口类型和 API 方法
3. 在组件中导入并使用

### 添加新组件
1. 在 `src/components/` 创建新的组件
2. 使用 Composition API 和 TypeScript
3. 在需要的地方导入使用

## 🔗 相关项目

- [BookSphere 后端](https://github.com/your-username/booksphere-backend) - Java + Spring Boot 后端服务
- [BookSphere 文档](https://github.com/your-username/booksphere-docs) - 项目文档

## 📄 许可证

MIT License

## 🤝 贡献指南

1. Fork 项目
2. 创建功能分支 (`git checkout -b feature/AmazingFeature`)
3. 提交更改 (`git commit -m 'Add some AmazingFeature'`)
4. 推送到分支 (`git push origin feature/AmazingFeature`)
5. 开启 Pull Request

## 📞 联系方式

如有问题或建议，请通过以下方式联系：
- 邮箱：your-email@example.com
- GitHub Issues

---

**Happy Coding!** 🚀