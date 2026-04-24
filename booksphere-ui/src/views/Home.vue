<template>
  <div class="home-container">
    <!-- 顶部导航栏 -->
    <header class="home-header">
      <div class="header-left">
        <h1 class="logo">📚 BookSphere</h1>
        <div class="search-box">
          <el-input
            v-model="searchKeyword"
            placeholder="搜索书籍、书评、用户..."
            size="large"
            @keyup.enter="handleSearch"
          >
            <template #prefix>
              <el-icon><Search /></el-icon>
            </template>
          </el-input>
        </div>
      </div>
      
      <div class="header-right">
        <el-button type="primary" @click="goToBookshelf">
          <el-icon><Collection /></el-icon>
          我的书架
        </el-button>
        <el-button @click="goToCommunity">
          <el-icon><ChatDotRound /></el-icon>
          社区
        </el-button>
        <el-button @click="goToSeckill">
          <el-icon><Lightning /></el-icon>
          限时秒杀
        </el-button>
        <el-dropdown @command="handleUserCommand">
          <div class="user-avatar">
            <el-avatar :size="40" :src="userInfo?.avatar">
              {{ userInfo?.nickname?.charAt(0) }}
            </el-avatar>
            <span class="user-name">{{ userInfo?.nickname }}</span>
            <el-icon><ArrowDown /></el-icon>
          </div>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="profile">
                <el-icon><User /></el-icon>
                个人中心
              </el-dropdown-item>
              <el-dropdown-item command="settings">
                <el-icon><Setting /></el-icon>
                设置
              </el-dropdown-item>
              <el-dropdown-item divided command="logout">
                <el-icon><SwitchButton /></el-icon>
                退出登录
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
    </header>

    <!-- 主要内容区域 -->
    <main class="home-main">
      <!-- 欢迎横幅 -->
      <div class="welcome-banner">
        <div class="banner-content">
          <h2>欢迎回来，{{ userInfo?.nickname }}！</h2>
          <p>今天想读什么书？让 AI 助手帮你找到最适合的阅读内容</p>
          <el-button type="primary" size="large" @click="goToUpload">
            <el-icon><Upload /></el-icon>
            上传新书
          </el-button>
        </div>
        <div class="banner-image">
          <img src="../assets/hero.png" alt="Reading">
        </div>
      </div>

      <!-- 功能卡片 -->
      <div class="feature-cards">
        <el-card class="feature-card" shadow="hover" @click="goToBookshelf">
          <div class="feature-icon">📖</div>
          <h3>我的书架</h3>
          <p>管理您的电子书收藏</p>
          <div class="feature-stats">
            <span>{{ bookCount }} 本书</span>
          </div>
        </el-card>
        
        <el-card class="feature-card" shadow="hover" @click="goToCommunity">
          <div class="feature-icon">👥</div>
          <h3>阅读社区</h3>
          <p>与书友分享阅读心得</p>
          <div class="feature-stats">
            <span>{{ postCount }} 条动态</span>
          </div>
        </el-card>
        
        <el-card class="feature-card" shadow="hover" @click="goToSeckill">
          <div class="feature-icon">⚡</div>
          <h3>限时秒杀</h3>
          <p>抢购热门电子书</p>
          <div class="feature-stats">
            <span>{{ seckillCount }} 个活动</span>
          </div>
        </el-card>
        
        <el-card class="feature-card" shadow="hover" @click="goToFeed">
          <div class="feature-icon">📰</div>
          <h3>动态 Feed</h3>
          <p>关注好友的最新动态</p>
          <div class="feature-stats">
            <span>{{ feedCount }} 条新动态</span>
          </div>
        </el-card>
      </div>

      <!-- 最近阅读 -->
      <div class="recent-section">
        <div class="section-header">
          <h3>最近阅读</h3>
          <el-button type="text" @click="goToBookshelf">查看全部</el-button>
        </div>
        <div class="book-list">
          <div v-for="book in recentBooks" :key="book.id" class="book-item" @click="openBookDetail(book.id)">
            <div class="book-cover">
              <img v-if="book.coverUrl" :src="book.coverUrl" :alt="book.title">
              <div v-else class="book-cover-placeholder">
                {{ book.title.charAt(0) }}
              </div>
            </div>
            <div class="book-info">
              <h4 class="book-title">{{ book.title }}</h4>
              <p class="book-author">{{ book.author }}</p>
              <div class="book-status">
                <el-tag v-if="book.parseStatus === 2" type="success" size="small">已解析</el-tag>
                <el-tag v-else-if="book.parseStatus === 1" type="warning" size="small">解析中</el-tag>
                <el-tag v-else type="info" size="small">未解析</el-tag>
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- 热门书评 -->
      <div class="hot-posts-section">
        <div class="section-header">
          <h3>热门书评</h3>
          <el-button type="text" @click="goToCommunity">查看更多</el-button>
        </div>
        <div class="posts-list">
          <el-card v-for="post in hotPosts" :key="post.id" class="post-card" shadow="hover">
            <template #header>
              <div class="post-header">
                <el-avatar :size="32" :src="post.avatar">
                  {{ post.username?.charAt(0) }}
                </el-avatar>
                <div class="post-user">
                  <span class="post-username">{{ post.username }}</span>
                  <span class="post-time">{{ formatTime(post.createdAt) }}</span>
                </div>
              </div>
            </template>
            <h4 class="post-title">{{ post.title }}</h4>
            <p class="post-content">{{ truncateContent(post.content, 100) }}</p>
            <div class="post-footer">
              <div class="post-stats">
                <span class="post-like">
                  <el-icon><Star /></el-icon>
                  {{ post.likeCount }}
                </span>
                <span class="post-comment">
                  <el-icon><ChatLineRound /></el-icon>
                  {{ post.commentCount }}
                </span>
              </div>
              <el-button type="text" @click="openPostDetail(post.id)">阅读全文</el-button>
            </div>
          </el-card>
        </div>
      </div>
    </main>

    <!-- 底部信息 -->
    <footer class="home-footer">
      <p>© 2024 BookSphere 智能阅读社交平台 | 让阅读更有趣</p>
    </footer>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { 
  Search, Collection, ChatDotRound, Lightning, 
  ArrowDown, User, Setting, SwitchButton,
  Upload, Star, ChatLineRound 
} from '@element-plus/icons-vue'
import { bookApi } from '../api/modules/book'
import { postApi } from '../api/modules/post'
import { seckillApi } from '../api/modules/seckill'
import type { Book } from '../api/modules/book'
import type { PostVO } from '../api/modules/post'

const router = useRouter()

// 状态
const searchKeyword = ref('')
const userInfo = ref<any>(null)
const bookCount = ref(0)
const postCount = ref(0)
const seckillCount = ref(0)
const feedCount = ref(0)
const recentBooks = ref<Book[]>([])
const hotPosts = ref<PostVO[]>([])

// 初始化数据
const initData = async () => {
  try {
    // 获取用户信息
    userInfo.value = JSON.parse(localStorage.getItem('booksphere_user') || '{}')
    
    // 获取书籍列表
    const booksResponse = await bookApi.getBookList()
    // 安全提取数据（兼容 AxiosResponse 包装和直接返回数据）
    const books = (booksResponse as any).data ? (booksResponse as any).data : booksResponse
    bookCount.value = books.length
    recentBooks.value = books.slice(0, 4)
    
    // 获取书评列表
    const postsResponse = await postApi.getPostList({ page: 1, size: 4 })
    const posts = (postsResponse as any).data ? (postsResponse as any).data : postsResponse
    postCount.value = posts.length
    hotPosts.value = posts
    
    // 获取秒杀活动数量
    const seckillsResponse = await seckillApi.getSeckillList()
    const seckills = (seckillsResponse as any).data ? (seckillsResponse as any).data : seckillsResponse
    seckillCount.value = seckills.length
    
    // 暂时设置feed数量
    feedCount.value = 12
  } catch (error) {
    console.error('初始化数据失败:', error)
  }
}

// 搜索处理
const handleSearch = () => {
  if (searchKeyword.value.trim()) {
    router.push({
      path: '/search',
      query: { keyword: searchKeyword.value }
    })
  }
}

// 用户命令处理
const handleUserCommand = (command: string) => {
  switch (command) {
    case 'profile':
      router.push('/profile')
      break
    case 'settings':
      router.push('/settings')
      break
    case 'logout':
      handleLogout()
      break
  }
}

// 退出登录
const handleLogout = () => {
  localStorage.removeItem('booksphere_token')
  localStorage.removeItem('booksphere_user')
  ElMessage.success('已退出登录')
  router.push('/login')
}

// 导航方法
const goToBookshelf = () => router.push('/bookshelf')
const goToCommunity = () => router.push('/community')
const goToSeckill = () => router.push('/seckill')
const goToFeed = () => router.push('/feed')
const goToUpload = () => router.push('/bookshelf?tab=upload')
const openBookDetail = (id: number) => router.push(`/book/${id}`)
const openPostDetail = (id: number) => router.push(`/post/${id}`)

// 工具函数
const formatTime = (time: string) => {
  const date = new Date(time)
  const now = new Date()
  const diff = now.getTime() - date.getTime()
  
  if (diff < 60000) return '刚刚'
  if (diff < 3600000) return `${Math.floor(diff / 60000)}分钟前`
  if (diff < 86400000) return `${Math.floor(diff / 3600000)}小时前`
  if (diff < 604800000) return `${Math.floor(diff / 86400000)}天前`
  
  return date.toLocaleDateString()
}

const truncateContent = (content: string, length: number) => {
  if (!content) return ''
  if (content.length <= length) return content
  return content.substring(0, length) + '...'
}

// 生命周期
onMounted(() => {
  initData()
})
</script>

<style scoped>
/* 样式保持不变，此处省略以节省篇幅，请使用原有样式 */
</style>