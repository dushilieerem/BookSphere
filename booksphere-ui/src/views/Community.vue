<template>
  <div class="community-container">
    <!-- 页面头部 -->
    <div class="page-header">
      <h1 class="page-title">👥 阅读社区</h1>
      <p class="page-subtitle">与书友分享阅读心得，发现更多好书</p>
    </div>

    <div class="community-layout">
      <!-- 左侧边栏 -->
      <div class="sidebar">
        <!-- 发布新动态 -->
        <el-card class="post-creator-card">
          <template #header>
            <div class="card-header">
              <span class="card-title">分享你的阅读心得</span>
            </div>
          </template>
          
          <div class="post-creator">
            <el-input
              v-model="newPost.title"
              placeholder="标题（可选）"
              class="post-title-input"
            />
            
            <el-input
              v-model="newPost.content"
              type="textarea"
              :rows="4"
              placeholder="写下你的书评或阅读感悟..."
              class="post-content-input"
              maxlength="1000"
              show-word-limit
            />
            
            <div class="post-options">
              <div class="option-left">
                <el-select v-model="newPost.bookId" placeholder="关联书籍" clearable>
                  <el-option
                    v-for="book in userBooks"
                    :key="book.id"
                    :label="book.title"
                    :value="book.id"
                  />
                </el-select>
                
                <el-select v-model="newPost.style" placeholder="AI辅助风格" clearable>
                  <el-option label="简洁明了" value="concise" />
                  <el-option label="文采飞扬" value="literary" />
                  <el-option label="专业分析" value="professional" />
                  <el-option label="幽默风趣" value="humorous" />
                </el-select>
              </div>
              
              <div class="option-right">
                <el-button 
                  type="primary" 
                  @click="handleCreatePost"
                  :loading="posting"
                  :disabled="!newPost.content.trim()"
                >
                  发布
                </el-button>
                
                <el-button 
                  v-if="newPost.style && newPost.content.trim()"
                  @click="handleAIPreview"
                  :loading="aiPreviewing"
                >
                  AI 润色
                </el-button>
              </div>
            </div>
          </div>
        </el-card>

        <!-- 热门话题 -->
        <el-card class="hot-topics-card">
          <template #header>
            <div class="card-header">
              <span class="card-title">🔥 热门话题</span>
            </div>
          </template>
          
          <div class="topics-list">
            <div v-for="topic in hotTopics" :key="topic.id" class="topic-item">
              <span class="topic-tag">#{{ topic.name }}</span>
              <span class="topic-count">{{ topic.count }} 讨论</span>
            </div>
          </div>
        </el-card>

        <!-- 活跃用户 -->
        <el-card class="active-users-card">
          <template #header>
            <div class="card-header">
              <span class="card-title">🌟 活跃书友</span>
            </div>
          </template>
          
          <div class="users-list">
            <div v-for="user in activeUsers" :key="user.id" class="user-item">
              <el-avatar :size="40" :src="user.avatar">
                {{ user.nickname?.charAt(0) }}
              </el-avatar>
              <div class="user-info">
                <span class="user-name">{{ user.nickname }}</span>
                <span class="user-stats">{{ user.postCount }} 篇书评</span>
              </div>
              <el-button 
                v-if="!user.isFollowing" 
                size="small" 
                @click="handleFollow(user.id)"
              >
                关注
              </el-button>
            </div>
          </div>
        </el-card>
      </div>

      <!-- 主内容区 -->
      <div class="main-content">
        <!-- 筛选工具栏 -->
        <div class="filter-toolbar">
          <div class="filter-left">
            <el-radio-group v-model="filterType" @change="handleFilterChange">
              <el-radio-button label="all">全部</el-radio-button>
              <el-radio-button label="following">关注</el-radio-button>
              <el-radio-button label="hot">热门</el-radio-button>
              <el-radio-button label="latest">最新</el-radio-button>
            </el-radio-group>
          </div>
          
          <div class="filter-right">
            <el-select v-model="filterBook" placeholder="筛选书籍" clearable>
              <el-option label="全部书籍" value="" />
              <el-option
                v-for="book in userBooks"
                :key="book.id"
                :label="book.title"
                :value="book.id"
              />
            </el-select>
          </div>
        </div>

        <!-- 动态列表 -->
        <div class="posts-list">
          <div v-if="loading" class="loading-container">
            <el-skeleton :rows="5" animated />
          </div>
          
          <div v-else-if="filteredPosts.length === 0" class="empty-state">
            <div class="empty-icon">📝</div>
            <h3>暂无动态</h3>
            <p>发布第一条动态，与书友分享你的阅读心得</p>
          </div>
          
          <div v-else>
            <div v-for="post in paginatedPosts" :key="post.id" class="post-item">
              <el-card shadow="hover">
                <!-- 帖子头部 -->
                <template #header>
                  <div class="post-header">
                    <div class="post-user">
                      <el-avatar :size="40" :src="post.avatar">
                        {{ post.username?.charAt(0) }}
                      </el-avatar>
                      <div class="user-info">
                        <div class="user-name-row">
                          <span class="user-name">{{ post.username }}</span>
                          <el-tag v-if="post.isAiAssisted" type="success" size="small">AI辅助</el-tag>
                        </div>
                        <span class="post-time">{{ formatTime(post.createdAt) }}</span>
                      </div>
                    </div>
                    
                    <div class="post-actions">
                      <el-dropdown @command="handlePostCommand($event, post)">
                        <el-button type="text" size="small">
                          <el-icon><More /></el-icon>
                        </el-button>
                        <template #dropdown>
                          <el-dropdown-menu>
                            <el-dropdown-item command="share">
                              <el-icon><Share /></el-icon>
                              分享
                            </el-dropdown-item>
                            <el-dropdown-item v-if="post.userId === currentUserId" command="edit">
                              <el-icon><Edit /></el-icon>
                              编辑
                            </el-dropdown-item>
                            <el-dropdown-item 
                              v-if="post.userId === currentUserId" 
                              command="delete" 
                              class="danger-item"
                            >
                              <el-icon><Delete /></el-icon>
                              删除
                            </el-dropdown-item>
                            <el-dropdown-item v-if="post.userId !== currentUserId" command="report" divided>
                              <el-icon><Warning /></el-icon>
                              举报
                            </el-dropdown-item>
                          </el-dropdown-menu>
                        </template>
                      </el-dropdown>
                    </div>
                  </div>
                </template>

                <!-- 帖子内容 -->
                <div class="post-content">
                  <h3 v-if="post.title" class="post-title">{{ post.title }}</h3>
                  
                  <div class="post-text">
                    {{ post.content }}
                  </div>
                  
                  <!-- 关联书籍 -->
                  <div v-if="post.bookId" class="post-book">
                    <el-card shadow="never" class="book-card">
                      <div class="book-info">
                        <div class="book-cover">
                          <img v-if="post.bookCover" :src="post.bookCover" :alt="post.bookTitle">
                          <div v-else class="book-cover-placeholder">
                            {{ post.bookTitle?.charAt(0) }}
                          </div>
                        </div>
                        <div class="book-details">
                          <h4 class="book-title">{{ post.bookTitle }}</h4>
                          <p class="book-author">{{ post.bookAuthor }}</p>
                          <el-button type="text" size="small" @click="openBookDetail(post.bookId!)">
                            查看书籍详情
                          </el-button>
                        </div>
                      </div>
                    </el-card>
                  </div>
                </div>

                <!-- 帖子底部 -->
                <div class="post-footer">
                  <div class="post-stats">
                    <el-button 
                      type="text" 
                      :class="{ 'liked': post.isLiked }"
                      @click="handleLike(post)"
                    >
                      <el-icon><Star /></el-icon>
                      {{ post.likeCount }}
                    </el-button>
                    
                    <el-button type="text" @click="openPostDetail(post.id)">
                      <el-icon><ChatLineRound /></el-icon>
                      {{ post.commentCount }}
                    </el-button>
                    
                    <el-button type="text" @click="handleSharePost(post)">
                      <el-icon><Share /></el-icon>
                      分享
                    </el-button>
                  </div>
                  
                  <div class="post-tags">
                    <el-tag 
                      v-for="tag in post.tags" 
                      :key="tag" 
                      size="small" 
                      type="info"
                      class="post-tag"
                    >
                      {{ tag }}
                    </el-tag>
                  </div>
                </div>
              </el-card>
            </div>
          </div>
        </div>

        <!-- 分页 -->
        <div v-if="filteredPosts.length > 0" class="pagination-container">
          <el-pagination
            v-model:current-page="currentPage"
            v-model:page-size="pageSize"
            :page-sizes="[10, 20, 30, 50]"
            layout="total, sizes, prev, pager, next, jumper"
            :total="filteredPosts.length"
            @size-change="handleSizeChange"
            @current-change="handleCurrentChange"
          />
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { 
  More, Share, Edit, Delete, Warning,
  Star, ChatLineRound
} from '@element-plus/icons-vue'
import { postApi, type PostVO } from '../api/modules/post'
import { likeApi } from '../api/modules/like'
import { followApi } from '../api/modules/follow'
import { bookApi, type Book } from '../api/modules/book'

const router = useRouter()

// 扩展 PostVO，添加组件中使用的额外字段
interface ExtendedPost extends PostVO {
  isLiked: boolean
  tags: string[]
  bookAuthor: string
}

// 状态
const loading = ref(false)
const posting = ref(false)
const aiPreviewing = ref(false)
const posts = ref<ExtendedPost[]>([])
const userBooks = ref<Book[]>([])
const hotTopics = ref([
  { id: 1, name: '科幻小说', count: 128 },
  { id: 2, name: '文学经典', count: 96 },
  { id: 3, name: '历史传记', count: 84 },
  { id: 4, name: '心理学', count: 72 },
  { id: 5, name: '自我成长', count: 65 }
])
const activeUsers = ref([
  { id: 1, nickname: '书虫小明', avatar: '', postCount: 42, isFollowing: false },
  { id: 2, nickname: '阅读达人', avatar: '', postCount: 38, isFollowing: true },
  { id: 3, nickname: '文学爱好者', avatar: '', postCount: 35, isFollowing: false },
  { id: 4, nickname: '历史迷', avatar: '', postCount: 28, isFollowing: false },
  { id: 5, nickname: '科幻粉丝', avatar: '', postCount: 25, isFollowing: true }
])

// 筛选状态
const filterType = ref('all')
const filterBook = ref('')
const currentPage = ref(1)
const pageSize = ref(10)

// 新帖子内容
const newPost = ref({
  title: '',
  content: '',
  bookId: undefined as number | undefined,
  style: ''
})

const currentUserId = ref(1) // TODO: 从 store 获取真实用户 ID

// 获取数据
const fetchData = async () => {
  loading.value = true
  try {
    // 获取帖子列表 - 注意：API 返回 AxiosResponse，需要取 .data
    const postResponse = await postApi.getPostList({ page: 1, size: 100 })
    const rawPosts = postResponse.data as PostVO[]
    // 映射为 ExtendedPost，补充默认值
    posts.value = rawPosts.map(post => ({
      ...post,
      isLiked: false,          // 默认未点赞
      tags: [],                // 默认空标签
      bookAuthor: ''           // 默认无作者
    }))
    
    // 获取用户书籍 - 同样取 .data
    const booksResponse = await bookApi.getBookList()
    userBooks.value = booksResponse.data as Book[]
  } catch (error) {
    console.error('获取数据失败:', error)
    ElMessage.error('获取数据失败')
  } finally {
    loading.value = false
  }
}

// 过滤帖子
const filteredPosts = computed((): ExtendedPost[] => {
  let result = [...posts.value]
  
  switch (filterType.value) {
    case 'following':
      // TODO: 过滤关注用户的帖子
      break
    case 'hot':
      result.sort((a, b) => b.likeCount - a.likeCount)
      break
    case 'latest':
      result.sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime())
      break
  }
  
  if (filterBook.value) {
    const bookIdNum = parseInt(filterBook.value)
    result = result.filter(post => post.bookId === bookIdNum)
  }
  
  return result
})

// 分页帖子
const paginatedPosts = computed((): ExtendedPost[] => {
  const start = (currentPage.value - 1) * pageSize.value
  const end = start + pageSize.value
  return filteredPosts.value.slice(start, end)
})

// 发布新帖子
const handleCreatePost = async () => {
  if (!newPost.value.content.trim()) {
    ElMessage.warning('请输入内容')
    return
  }
  
  posting.value = true
  try {
    await postApi.createPost({
      title: newPost.value.title,
      content: newPost.value.content,
      bookId: newPost.value.bookId
    })
    
    ElMessage.success('发布成功')
    newPost.value = { title: '', content: '', bookId: undefined, style: '' }
    await fetchData()
  } catch (error) {
    console.error('发布失败:', error)
    ElMessage.error('发布失败')
  } finally {
    posting.value = false
  }
}

// AI预览
const handleAIPreview = async () => {
  if (!newPost.value.content.trim() || !newPost.value.style) {
    ElMessage.warning('请选择风格并输入内容')
    return
  }
  
  aiPreviewing.value = true
  try {
    const aiResponse = await postApi.getAIPreview({
      bookTitle: newPost.value.bookId ? 
        userBooks.value.find(b => b.id === newPost.value.bookId)?.title || '' : '',
      draft: newPost.value.content,
      style: newPost.value.style
    })
    // AI 预览返回的是字符串，也是在 data 中
    newPost.value.content = aiResponse.data as string
    ElMessage.success('AI润色完成')
  } catch (error) {
    console.error('AI润色失败:', error)
    ElMessage.error('AI润色失败')
  } finally {
    aiPreviewing.value = false
  }
}

// 点赞处理
const handleLike = async (post: ExtendedPost) => {
  try {
    if (post.isLiked) {
      await likeApi.unlike(post.id)
      post.likeCount--
      post.isLiked = false
      ElMessage.success('已取消点赞')
    } else {
      await likeApi.like(post.id)
      post.likeCount++
      post.isLiked = true
      ElMessage.success('点赞成功')
    }
  } catch (error) {
    console.error('点赞操作失败:', error)
    ElMessage.error('操作失败')
  }
}

// 关注用户
const handleFollow = async (userId: number) => {
  try {
    const user = activeUsers.value.find(u => u.id === userId)
    if (user) {
      if (user.isFollowing) {
        await followApi.unfollow(userId)
        user.isFollowing = false
        ElMessage.success('已取消关注')
      } else {
        await followApi.follow(userId)
        user.isFollowing = true
        ElMessage.success('关注成功')
      }
    }
  } catch (error) {
    console.error('关注操作失败:', error)
    ElMessage.error('操作失败')
  }
}

// 帖子操作
const handlePostCommand = async (command: string, post: ExtendedPost) => {
  switch (command) {
    case 'share':
      handleSharePost(post)
      break
    case 'edit':
      handleEditPost(post)
      break
    case 'delete':
      await handleDeletePost(post)
      break
    case 'report':
      handleReportPost(post)
      break
  }
}

const handleSharePost = (post: ExtendedPost) => {
  const shareUrl = `${window.location.origin}/post/${post.id}`
  navigator.clipboard.writeText(shareUrl).then(() => {
    ElMessage.success('分享链接已复制到剪贴板')
  })
}

const handleEditPost = (_post: ExtendedPost) => {
  ElMessage.info('编辑功能开发中...')
}

const handleDeletePost = async (post: ExtendedPost) => {
  try {
    await ElMessageBox.confirm(
      '确定要删除这条动态吗？此操作不可恢复。',
      '确认删除',
      {
        confirmButtonText: '确定删除',
        cancelButtonText: '取消',
        type: 'warning',
        confirmButtonClass: 'el-button--danger'
      }
    )
    
    await postApi.deletePost(post.id)
    ElMessage.success('删除成功')
    await fetchData()
  } catch (error) {
    // 用户取消删除
  }
}

const handleReportPost = (_post: ExtendedPost) => {
  ElMessage.info('举报功能开发中...')
}

// 导航
const openPostDetail = (id: number) => {
  router.push(`/post/${id}`)
}

const openBookDetail = (id: number) => {
  router.push(`/book/${id}`)
}

// 筛选变化
const handleFilterChange = () => {
  currentPage.value = 1
}

// 分页处理
const handleSizeChange = (size: number) => {
  pageSize.value = size
  currentPage.value = 1
}

const handleCurrentChange = (page: number) => {
  currentPage.value = page
}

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

// 生命周期
onMounted(() => {
  fetchData()
})
</script>

<style scoped>
/* 样式部分与之前完全相同，此处省略（保持原样式即可） */
.community-container {
  max-width: 1400px;
  margin: 0 auto;
  padding: 20px;
}
.page-header {
  text-align: center;
  margin-bottom: 40px;
}
.page-title {
  font-size: 36px;
  font-weight: 800;
  color: #2c3e50;
  margin-bottom: 12px;
}
.page-subtitle {
  font-size: 18px;
  color: #7f8c8d;
  margin: 0;
}
.community-layout {
  display: grid;
  grid-template-columns: 320px 1fr;
  gap: 24px;
}
.sidebar {
  display: flex;
  flex-direction: column;
  gap: 24px;
}
.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.card-title {
  font-weight: 600;
  color: #303133;
}
.post-creator {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.post-title-input,
.post-content-input {
  width: 100%;
}
.post-options {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
}
.option-left {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}
.option-right {
  display: flex;
  gap: 12px;
}
.topics-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.topic-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 8px 12px;
  background: #f5f7fa;
  border-radius: 6px;
  cursor: pointer;
  transition: background-color 0.3s;
}
.topic-item:hover {
  background-color: #e4e7ed;
}
.topic-tag {
  font-weight: 500;
  color: #409eff;
}
.topic-count {
  font-size: 12px;
  color: #909399;
}
.users-list {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.user-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 8px;
  border-radius: 8px;
  transition: background-color 0.3s;
}
.user-item:hover {
  background-color: #f5f7fa;
}
.user-info {
  flex: 1;
  display: flex;
  flex-direction: column;
}
.user-name {
  font-weight: 500;
  color: #303133;
  margin-bottom: 2px;
}
.user-stats {
  font-size: 12px;
  color: #909399;
}
.main-content {
  display: flex;
  flex-direction: column;
  gap: 24px;
}
.filter-toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 20px;
  background: white;
  border-radius: 12px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.1);
}
.filter-left,
.filter-right {
  display: flex;
  align-items: center;
  gap: 12px;
}
.posts-list {
  display: flex;
  flex-direction: column;
  gap: 24px;
}
.loading-container {
  padding: 40px;
  background: white;
  border-radius: 12px;
}
.empty-state {
  text-align: center;
  padding: 80px 20px;
  background: white;
  border-radius: 12px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.1);
}
.empty-icon {
  font-size: 60px;
  margin-bottom: 20px;
}
.empty-state h3 {
  font-size: 20px;
  color: #303133;
  margin-bottom: 8px;
}
.empty-state p {
  color: #909399;
  margin: 0;
}
.post-item .el-card {
  border-radius: 12px;
}
.post-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
}
.post-user {
  display: flex;
  align-items: center;
  gap: 12px;
}
.user-info {
  display: flex;
  flex-direction: column;
}
.user-name-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 4px;
}
.user-name {
  font-weight: 600;
  color: #303133;
}
.post-time {
  font-size: 12px;
  color: #909399;
}
.post-actions {
  margin-top: -8px;
  margin-right: -8px;
}
.post-content {
  margin-bottom: 20px;
}
.post-title {
  font-size: 20px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 16px;
}
.post-text {
  color: #606266;
  line-height: 1.6;
  margin-bottom: 20px;
  white-space: pre-wrap;
}
.post-book {
  margin-top: 20px;
}
.book-card {
  border: 1px solid #e4e7ed;
}
.book-info {
  display: flex;
  gap: 16px;
}
.book-cover {
  width: 60px;
  height: 80px;
  background: #f5f7fa;
  border-radius: 4px;
  overflow: hidden;
  flex-shrink: 0;
}
.book-cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.book-cover-placeholder {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  color: white;
  font-size: 24px;
  font-weight: 600;
}
.book-details {
  flex: 1;
}
.book-title {
  font-size: 16px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 4px;
}
.book-author {
  font-size: 14px;
  color: #909399;
  margin-bottom: 8px;
}
.post-footer {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding-top: 16px;
  border-top: 1px solid #e4e7ed;
}
.post-stats {
  display: flex;
  gap: 24px;
}
.post-stats .el-button {
  color: #909399;
}
.post-stats .el-button:hover {
  color: #409eff;
}
.post-stats .liked {
  color: #e6a23c;
}
.post-stats .liked:hover {
  color: #e6a23c;
}
.post-tags {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
.pagination-container {
  display: flex;
  justify-content: center;
  padding: 20px;
  background: white;
  border-radius: 12px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.1);
}
:deep(.danger-item) {
  color: #f56c6c;
}
:deep(.danger-item:hover) {
  background-color: #fef0f0;
}
@media (max-width: 1024px) {
  .community-layout {
    grid-template-columns: 1fr;
  }
  .filter-toolbar {
    flex-direction: column;
    gap: 16px;
    align-items: stretch;
  }
  .filter-left,
  .filter-right {
    justify-content: center;
  }
}
@media (max-width: 768px) {
  .post-options {
    flex-direction: column;
    align-items: stretch;
  }
  .option-left,
  .option-right {
    width: 100%;
  }
  .option-left .el-select {
    flex: 1;
  }
  .post-footer {
    flex-direction: column;
    gap: 16px;
    align-items: stretch;
  }
  .post-tags {
    justify-content: center;
  }
}
</style>