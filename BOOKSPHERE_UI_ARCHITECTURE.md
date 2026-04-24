# BookSphere 前端应用架构

## 🎯 项目概述

BookSphere-UI 是基于 Vue 3 + TypeScript + Vite 的现代化 SPA 应用，提供用户友好的书籍管理、阅读、搜索、AI 对话等功能。采用组件化架构，实现高效的前后端交互。

## ⚔️ 核心功能模块

### 战役一：响应式 UI 框架 ✅

**核心痛点解决**：跨设备适配困难

**企业级方案**：

1. **Element Plus 组件库**：开箱即用的企业级 UI
2. **Responsive 设计**：自适应各种屏幕尺寸
3. **主题定制**：支持深色/浅色主题切换
4. **国际化支持**：多语言支持（i18n）

**关键代码**：

- `App.vue` - 根组件
- 组件库配置和主题定制
- 国际化配置

### 战役二：状态管理 ✅

**核心痛点解决**：组件间状态传递复杂

**企业级方案**：

1. **Pinia 状态管理**：替代 Vuex，更简洁
2. **模块化 Store**：user、book、search 等独立模块
3. **持久化**：状态保存到 localStorage
4. **时间旅行调试**：开发者工具支持

**关键代码**：

- `stores/userStore.ts` - 用户状态
- `stores/bookStore.ts` - 图书状态
- `stores/searchStore.ts` - 搜索状态

### 战役三：API 集成 ✅

**核心痛点解决**：HTTP 请求分散在各组件

**企业级方案**：

1. **API 服务层**：统一的 HTTP 客户端封装
2. **请求拦截**：自动添加 Token、请求 ID
3. **响应拦截**：统一错误处理、重试机制
4. **加载状态管理**：loading、error、success 三态

**关键代码**：

- `api/http.ts` - 自定义 axios 实例
- `api/userApi.ts` - 用户 API
- `api/bookApi.ts` - 图书 API
- `api/searchApi.ts` - 搜索 API

### 战役四：实时交互 ✅

**核心痛点解决**：无法实时获取服务器推送

**企业级方案**：

1. **WebSocket 长连接**：实时进度推送
2. **自动重连**：连接断开自动重新连接
3. **心跳检测**：定期发送心跳保持连接活跃
4. **消息队列**：离线消息缓存

**关键代码**：

- `utils/websocket.ts` - WebSocket 管理
- `views/BookProgress.vue` - 进度展示组件

## 🏗️ 架构设计

### 1. 前端架构图

```
┌─────────────────────────────────────────┐
│         BookSphere 前端应用             │
│      (Vue 3 + TypeScript + Vite)       │
│                                         │
│ ┌───────────────────────────────────┐ │
│ │         路由层 (Vue Router)       │ │
│ │  • 首页    • 书架    • 搜索       │ │
│ │  • 阅读    • 个人资料 • 管理后台  │ │
│ └───────┬─────────────────────────┬─┘ │
│         │                         │    │
│ ┌───────▼─────────────────────────▼──┐ │
│ │      视图层 (Components)            │ │
│ │  ┌────────┐  ┌────────┐  ┌─────┐  │ │
│ │  │书籍卡片│  │搜索框  │  │对话框│ │ │
│ │  └────────┘  └────────┘  └─────┘  │ │
│ │  ┌──────────────────────────────┐  │ │
│ │  │      实时进度显示组件         │  │ │
│ │  │   (WebSocket 连接推送)        │  │ │
│ │  └──────────────────────────────┘  │ │
│ └───────┬──────────────────────────┬─┘ │
│         │                          │    │
│ ┌───────▼──────────────────────────▼──┐ │
│ │   状态管理层 (Pinia Stores)         │ │
│ │  • UserStore  • BookStore           │ │
│ │  • SearchStore • ChatStore          │ │
│ │  • UIStore                          │ │
│ │  (所有状态 localStorage 持久化)     │ │
│ └───────┬──────────────────────────┬─┘ │
│         │                          │    │
│ ┌───────▼──────────────────────────▼──┐ │
│ │    API 服务层 (api/*.ts)            │ │
│ │  userApi.ts    bookApi.ts           │ │
│ │  searchApi.ts  chatApi.ts           │ │
│ │                                     │ │
│ │  ┌──────────────────────────────┐  │ │
│ │  │  HTTP 客户端 (Axios)          │  │ │
│ │  │  • 请求拦截: Token 注入      │  │ │
│ │  │  • 响应拦截: 错误处理        │  │ │
│ │  │  • 重试机制: 自动重试        │  │ │
│ │  └──────────────────────────────┘  │ │
│ │                                     │ │
│ │  ┌──────────────────────────────┐  │ │
│ │  │ WebSocket 客户端              │  │ │
│ │  │ • 自动重连                    │  │ │
│ │  │ • 心跳检测                    │  │ │
│ │  │ • 消息队列                    │  │ │
│ │  └──────────────────────────────┘  │ │
│ └─────────────────────────────────────┘ │
└──────────────┬──────────────────────────┘
               │ HTTP/WebSocket
               ▼
        API 网关 (8080)
```

### 2. 项目结构

```
booksphere-ui/
├── src/
│   ├── api/                      # API 服务层
│   │   ├── http.ts               # Axios 实例
│   │   ├── userApi.ts            # 用户接口
│   │   ├── bookApi.ts            # 图书接口
│   │   ├── searchApi.ts          # 搜索接口
│   │   └── chatApi.ts            # 对话接口
│   ├── views/                    # 页面组件
│   │   ├── Home.vue              # 首页
│   │   ├── BookShelf.vue         # 书架
│   │   ├── Reading.vue           # 阅读页
│   │   ├── Search.vue            # 搜索页
│   │   ├── Chat.vue              # AI 对话
│   │   ├── BookProgress.vue      # 上传进度
│   │   └── Profile.vue           # 个人资料
│   ├── components/               # 可复用组件
│   │   ├── BookCard.vue          # 书籍卡片
│   │   ├── SearchBar.vue         # 搜索框
│   │   ├── ChatBox.vue           # 对话框
│   │   ├── ProgressBar.vue       # 进度条
│   │   └── NavBar.vue            # 导航栏
│   ├── stores/                   # Pinia 状态管理
│   │   ├── userStore.ts          # 用户状态
│   │   ├── bookStore.ts          # 图书状态
│   │   ├── searchStore.ts        # 搜索状态
│   │   ├── chatStore.ts          # 对话状态
│   │   └── uiStore.ts            # UI 状态
│   ├── router/                   # Vue Router 路由
│   │   └── index.ts              # 路由配置
│   ├── utils/                    # 工具函数
│   │   ├── websocket.ts          # WebSocket 管理
│   │   ├── storage.ts            # 本地存储
│   │   ├── date.ts               # 日期处理
│   │   └── validator.ts          # 数据校验
│   ├── types/                    # TypeScript 类型定义
│   │   ├── index.ts              # 通用类型
│   │   ├── api.ts                # API 响应类型
│   │   ├── models.ts             # 数据模型类型
│   │   └── router.ts             # 路由类型
│   ├── assets/                   # 静态资源
│   │   ├── images/               # 图片
│   │   ├── icons/                # 图标
│   │   └── styles/               # 全局样式
│   ├── App.vue                   # 根组件
│   ├── main.ts                   # 入口文件
│   └── style.css                 # 全局样式
├── package.json
├── tsconfig.json
├── vite.config.ts
└── README.md
```

### 3. 核心数据流

```
用户操作 → [View 组件]
    ↓
  Dispatch Action (Pinia)
    ↓
[State Store] → 状态更新
    ↓
  Call API (HTTP 请求)
    ↓
┌─ Axios 拦截 ─────────────┐
│ 1. 请求拦截             │
│    • 添加 Token          │
│    • 添加 Request-ID     │
│ 2. 响应拦截             │
│    • 处理 401 (重新登录) │
│    • 处理 500 (错误提示) │
│    • 自动重试 (3 次)    │
└──────────────────────────┘
    ↓
[后端服务]
    ↓
返回响应
    ↓
更新 Store 状态
    ↓
UI 组件自动响应式更新
```

## 🚀 核心技术栈

- **Vue 3** - 渐进式框架
- **TypeScript** - 类型安全
- **Vite** - 构建工具
- **Vue Router** - 路由管理
- **Pinia** - 状态管理
- **Axios** - HTTP 客户端
- **Element Plus** - UI 组件库
- **ECharts** - 数据可视化

## 📊 页面清单

| 页面                | 功能                     |
| ------------------- | ------------------------ |
| 首页 (Home)         | 推荐书籍、热点内容       |
| 书架 (BookShelf)    | 已上传书籍列表、批量操作 |
| 搜索 (Search)       | 全文搜索、高级筛选、排序 |
| 阅读 (Reading)      | 书籍内容展示、AI 对话    |
| AI 对话 (Chat)      | 基于书籍内容的问答       |
| 上传进度 (Progress) | 实时上传进度显示         |
| 个人资料 (Profile)  | 用户信息、账号设置       |

## 🔧 关键配置

```typescript
// vite.config.ts
export default defineConfig({
  plugins: [vue()],
  server: {
    proxy: {
      "/api": {
        target: "http://localhost:8080",
        changeOrigin: true,
      },
    },
  },
  build: {
    rollupOptions: {
      output: {
        manualChunks: {
          vendor: ["vue", "axios", "pinia"],
          ui: ["element-plus"],
        },
      },
    },
  },
});
```

## 🧪 测试覆盖

- **单元测试**: Vitest + Vue Test Utils
- **集成测试**: Cypress E2E
- **性能测试**: Lighthouse

---

**最后更新**: 2026年4月  
**版本**: 1.0.0
