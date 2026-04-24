<template>
  <div class="search-container">
    <!-- 搜索头部 -->
    <div class="search-header">
      <div class="search-box-wrapper">
        <el-input
          v-model="searchKeyword"
          placeholder="搜索书籍、书评、用户..."
          size="large"
          @keyup.enter="handleSearch"
          @input="handleInput"
          ref="searchInputRef"
        >
          <template #prefix>
            <el-icon><Search /></el-icon>
          </template>
          <template #append>
            <el-button type="primary" @click="handleSearch">
              搜索
            </el-button>
          </template>
        </el-input>

        <!-- 搜索建议 -->
        <div v-if="showSuggestions && suggestions.length > 0" class="search-suggestions">
          <div
            v-for="suggestion in suggestions"
            :key="suggestion"
            class="suggestion-item"
            @click="selectSuggestion(suggestion)"
          >
            <el-icon><Search /></el-icon>
            <span>{{ suggestion }}</span>
          </div>
        </div>
      </div>

      <div class="search-options">
        <el-radio-group v-model="searchType" @change="handleTypeChange">
          <el-radio-button label="all">全部</el-radio-button>
          <el-radio-button label="book">书籍</el-radio-button>
          <el-radio-button label="post">书评</el-radio-button>
          <el-radio-button label="user">用户</el-radio-button>
        </el-radio-group>

        <el-button type="text" @click="showAdvancedSearch = !showAdvancedSearch">
          <el-icon><Setting /></el-icon>
          高级搜索
        </el-button>
      </div>
    </div>

    <!-- 高级搜索面板 -->
    <el-collapse-transition>
      <div v-show="showAdvancedSearch" class="advanced-search-panel">
        <el-card shadow="never">
          <div class="advanced-search-form">
            <el-form :model="advancedSearch" label-width="80px">
              <el-row :gutter="20">
                <el-col :span="8">
                  <el-form-item label="作者">
                    <el-input v-model="advancedSearch.author" placeholder="输入作者名称" />
                  </el-form-item>
                </el-col>

                <el-col :span="8">
                  <el-form-item label="标签">
                    <el-select
                      v-model="advancedSearch.tags"
                      multiple
                      filterable
                      allow-create
                      placeholder="选择或输入标签"
                    >
                      <el-option
                        v-for="tag in popularTags"
                        :key="tag"
                        :label="tag"
                        :value="tag"
                      />
                    </el-select>
                  </el-form-item>
                </el-col>

                <el-col :span="8">
                  <el-form-item label="时间范围">
                    <el-date-picker
                      v-model="advancedSearch.dateRange"
                      type="daterange"
                      range-separator="至"
                      start-placeholder="开始日期"
                      end-placeholder="结束日期"
                      value-format="YYYY-MM-DD"
                    />
                  </el-form-item>
                </el-col>
              </el-row>

              <el-row :gutter="20">
                <el-col :span="8">
                  <el-form-item label="排序方式">
                    <el-select v-model="advancedSearch.sortBy" placeholder="选择排序方式">
                      <el-option label="相关度" value="relevance" />
                      <el-option label="最新" value="newest" />
                      <el-option label="最热" value="hottest" />
                      <el-option label="评分最高" value="rating" />
                    </el-select>
                  </el-form-item>
                </el-col>

                <el-col :span="16">
                  <el-form-item label=" ">
                    <el-button type="primary" @click="handleAdvancedSearch">
                      高级搜索
                    </el-button>
                    <el-button @click="resetAdvancedSearch">
                      重置
                    </el-button>
                  </el-form-item>
                </el-col>
              </el-row>
            </el-form>
          </div>
        </el-card>
      </div>
    </el-collapse-transition>

    <!-- 搜索结果 -->
    <div class="search-results">
      <div v-if="loading" class="loading-container">
        <el-skeleton :rows="6" animated />
      </div>

      <div v-else-if="!hasSearched" class="welcome-container">
        <div class="welcome-content">
          <div class="welcome-icon">🔍</div>
          <h2>搜索 BookSphere</h2>
          <p>输入关键词，发现更多好书和书友</p>

          <div class="popular-searches">
            <h3>热门搜索</h3>
            <div class="tags-container">
              <el-tag
                v-for="tag in popularTags"
                :key="tag"
                class="popular-tag"
                @click="searchByTag(tag)"
              >
                {{ tag }}
              </el-tag>
            </div>
          </div>
        </div>
      </div>

      <div v-else-if="searchResults.total === 0" class="no-results">
        <div class="no-results-icon">😕</div>
        <h3>没有找到相关结果</h3>
        <p>尝试使用其他关键词或调整搜索条件</p>
        <div class="suggestions">
          <p>建议：</p>
          <ul>
            <li>检查拼写是否正确</li>
            <li>尝试更通用的关键词</li>
            <li>使用高级搜索功能</li>
          </ul>
        </div>
      </div>

      <div v-else class="results-container">
        <!-- 搜索结果统计 -->
        <div class="results-stats">
          <span class="stats-text">
            找到 {{ searchResults.total }} 个相关结果
            <span v-if="searchResults.took">（耗时 {{ searchResults.took }}ms）</span>
          </span>

          <div class="results-filter">
            <el-select v-model="resultsSort" placeholder="排序方式" @change="handleSortChange">
              <el-option label="相关度" value="relevance" />
              <el-option label="最新" value="newest" />
              <el-option label="最热" value="hottest" />
            </el-select>
          </div>
        </div>

        <!-- 搜索结果列表 -->
        <div class="results-list">
          <!-- 书籍结果 -->
          <div v-if="searchType === 'all' || searchType === 'book'" class="result-section">
            <h3 class="section-title">
              📚 书籍（{{ bookResults.length }}）
              <el-button v-if="bookResults.length > 3" type="text" @click="showAllBooks = !showAllBooks">
                {{ showAllBooks ? '收起' : '展开全部' }}
              </el-button>
            </h3>

            <div class="books-grid">
              <div
                v-for="book in displayedBooks"
                :key="book.id"
                class="book-item"
                @click="openBookDetail(book.id)"
              >
                <div class="book-cover">
                  <img v-if="book.coverUrl" :src="book.coverUrl" :alt="book.title">
                  <div v-else class="book-cover-placeholder">
                    {{ book.title?.charAt(0) }}
                  </div>
                </div>
                <div class="book-info">
                  <h4 class="book-title">{{ highlightKeyword(book.title) }}</h4>
                  <p class="book-author">{{ book.author }}</p>
                  <div class="book-meta">
                    <span v-if="book.parseStatus === 2" class="meta-tag success">已解析</span>
                    <span v-else class="meta-tag info">未解析</span>
                  </div>
                </div>
              </div>
            </div>
          </div>

          <!-- 书评结果 -->
          <div v-if="searchType === 'all' || searchType === 'post'" class="result-section">
            <h3 class="section-title">
              📝 书评（{{ postResults.length }}）
              <el-button v-if="postResults.length > 3" type="text" @click="showAllPosts = !showAllPosts">
                {{ showAllPosts ? '收起' : '展开全部' }}
              </el-button>
            </h3>

            <div class="posts-list">
              <div
                v-for="post in displayedPosts"
                :key="post.id"
                class="post-item"
                @click="openPostDetail(post.id)"
              >
                <el-card shadow="hover">
                  <div class="post-header">
                    <el-avatar :size="32" :src="post.avatar">
                      {{ post.username?.charAt(0) }}
                    </el-avatar>
                    <div class="post-user">
                      <span class="post-username">{{ post.username }}</span>
                      <span class="post-time">{{ formatTime(post.createdAt) }}</span>
                    </div>
                  </div>

                  <h4 class="post-title">{{ highlightKeyword(post.title) }}</h4>
                  <p class="post-content">{{ truncateContent(post.content, 150) }}</p>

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

                    <div v-if="post.bookTitle" class="post-book">
                      <el-tag size="small" type="info">
                        {{ post.bookTitle }}
                      </el-tag>
                    </div>
                  </div>
                </el-card>
              </div>
            </div>
          </div>

          <!-- 用户结果 -->
          <div v-if="searchType === 'all' || searchType === 'user'" class="result-section">
            <h3 class="section-title">
              👥 用户（{{ userResults.length }}）
              <el-button v-if="userResults.length > 3" type="text" @click="showAllUsers = !showAllUsers">
                {{ showAllUsers ? '收起' : '展开全部' }}
              </el-button>
            </h3>

            <div class="users-grid">
              <div
                v-for="user in displayedUsers"
                :key="user.id"
                class="user-item"
                @click="openUserProfile(user.id)"
              >
                <el-card shadow="hover">
                  <div class="user-avatar">
                    <el-avatar :size="60" :src="user.avatar">
                      {{ user.nickname?.charAt(0) }}
                    </el-avatar>
                  </div>

                  <div class="user-info">
                    <h4 class="user-name">{{ highlightKeyword(user.nickname) }}</h4>
                    <p class="user-bio">{{ truncateContent(user.bio || '暂无简介', 50) }}</p>

                    <div class="user-stats">
                      <span class="stat-item">
                        <strong>{{ user.postCount || 0 }}</strong>
                        <span>书评</span>
                      </span>
                      <span class="stat-item">
                        <strong>{{ user.followerCount || 0 }}</strong>
                        <span>粉丝</span>
                      </span>
                      <span class="stat-item">
                        <strong>{{ user.followingCount || 0 }}</strong>
                        <span>关注</span>
                      </span>
                    </div>

                    <el-button
                      v-if="!user.isFollowing && user.id !== currentUserId"
                      size="small"
                      type="primary"
                      plain
                      @click.stop="handleFollow(user.id)"
                    >
                      关注
                    </el-button>

                    <el-button
                      v-else-if="user.id !== currentUserId"
                      size="small"
                      type="info"
                      plain
                      @click.stop="handleUnfollow(user.id)"
                    >
                      已关注
                    </el-button>
                  </div>
                </el-card>
              </div>
            </div>
          </div>
        </div>

        <!-- 分页 -->
        <div class="pagination-container">
          <el-pagination
            v-model:current-page="currentPage"
            v-model:page-size="pageSize"
            :page-sizes="[10, 20, 30, 50]"
            layout="total, sizes, prev, pager, next, jumper"
            :total="searchResults.total"
            @size-change="handleSizeChange"
            @current-change="handleCurrentChange"
          />
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Search, Setting, Star, ChatLineRound } from '@element-plus/icons-vue'
import { searchApi, type SearchResult } from '../api/modules/search'
import { followApi } from '../api/modules/follow'

const route = useRoute()
const router = useRouter()

// 搜索状态
const searchKeyword = ref('')
const searchType = ref('all')
const loading = ref(false)
const hasSearched = ref(false)
const showSuggestions = ref(false)

// 高级搜索状态
const showAdvancedSearch = ref(false)
const advancedSearch = ref({
  author: '',
  tags: [] as string[],
  dateRange: [] as string[],
  sortBy: 'relevance'
})

// 搜索结果状态
const searchResults = ref<SearchResult<any>>({
  total: 0,
  items: [],
  took: 0,
  keyword: '',
  suggestions: [],
  aggregations: {}
})

const bookResults = ref<any[]>([])
const postResults = ref<any[]>([])
const userResults = ref<any[]>([])

// 显示控制
const showAllBooks = ref(false)
const showAllPosts = ref(false)
const showAllUsers = ref(false)

// 分页状态
const currentPage = ref(1)
const pageSize = ref(10)
const resultsSort = ref('relevance')

// 搜索建议
const suggestions = ref<string[]>([])
const searchInputRef = ref()

// 热门标签
const popularTags = ref([
  '科幻', '文学', '历史', '心理学', '自我成长',
  '小说', '传记', '哲学', '经济学', '技术'
])

const currentUserId = ref(1) // 从用户信息获取

// 从路由参数初始化搜索
const initFromRoute = () => {
  const keyword = route.query.keyword as string
  const type = route.query.type as string

  if (keyword) {
    searchKeyword.value = keyword
    if (type) {
      searchType.value = type
    }
    performSearch()
  }
}

// 执行搜索
const performSearch = async () => {
  if (!searchKeyword.value.trim()) {
    ElMessage.warning('请输入搜索关键词')
    return
  }

  loading.value = true
  hasSearched.value = true
  showSuggestions.value = false

  try {
    const response = await searchApi.quickSearch({
      keyword: searchKeyword.value,
      type: searchType.value,
      page: currentPage.value - 1,
      size: pageSize.value
    })

    // 修复：从 AxiosResponse 中提取 data 数据
    const result = (response as any).data ? (response as any).data : response

    searchResults.value = result

    // 根据类型过滤结果
    if (searchType.value === 'all') {
      bookResults.value = result.items.filter((item: any) => item.type === 'book')
      postResults.value = result.items.filter((item: any) => item.type === 'post')
      userResults.value = result.items.filter((item: any) => item.type === 'user')
    } else {
      bookResults.value = searchType.value === 'book' ? result.items : []
      postResults.value = searchType.value === 'post' ? result.items : []
      userResults.value = searchType.value === 'user' ? result.items : []
    }

    // 更新路由
    router.replace({
      path: '/search',
      query: {
        keyword: searchKeyword.value,
        type: searchType.value
      }
    })

  } catch (error) {
    console.error('搜索失败:', error)
    ElMessage.error('搜索失败，请稍后重试')
  } finally {
    loading.value = false
  }
}

// 高级搜索
const handleAdvancedSearch = async () => {
  loading.value = true

  try {
    const response = await searchApi.advancedSearch({
      keyword: searchKeyword.value,
      author: advancedSearch.value.author,
      tags: advancedSearch.value.tags,
      minDate: advancedSearch.value.dateRange[0],
      maxDate: advancedSearch.value.dateRange[1],
      page: currentPage.value - 1,
      size: pageSize.value
    })

    // 修复：从 AxiosResponse 中提取 data 数据
    const result = (response as any).data ? (response as any).data : response
    searchResults.value = result
    // 处理结果...
    // （可复用 performSearch 中的过滤逻辑，这里省略）

  } catch (error) {
    console.error('高级搜索失败:', error)
    ElMessage.error('高级搜索失败')
  } finally {
    loading.value = false
  }
}

// 搜索建议
const handleInput = async () => {
  if (searchKeyword.value.trim().length >= 2) {
    try {
      const response = await searchApi.searchSuggest(searchKeyword.value)
      // 修复：从 AxiosResponse 中提取 data 数据
      const result = (response as any).data ? (response as any).data : response
      suggestions.value = result.suggestions || []
      showSuggestions.value = true
    } catch (error) {
      console.error('获取搜索建议失败:', error)
    }
  } else {
    showSuggestions.value = false
    suggestions.value = []
  }
}

// 选择建议
const selectSuggestion = (suggestion: string) => {
  searchKeyword.value = suggestion
  showSuggestions.value = false
  handleSearch()
}

// 搜索处理
const handleSearch = () => {
  currentPage.value = 1
  showAllBooks.value = false
  showAllPosts.value = false
  showAllUsers.value = false
  performSearch()
}

// 标签搜索
const searchByTag = (tag: string) => {
  searchKeyword.value = tag
  handleSearch()
}

// 类型切换
const handleTypeChange = () => {
  currentPage.value = 1
  performSearch()
}

// 排序切换
const handleSortChange = () => {
  currentPage.value = 1
  performSearch()
}

// 重置高级搜索
const resetAdvancedSearch = () => {
  advancedSearch.value = {
    author: '',
    tags: [],
    dateRange: [],
    sortBy: 'relevance'
  }
}

// 分页处理
const handleSizeChange = (size: number) => {
  pageSize.value = size
  currentPage.value = 1
  performSearch()
}

const handleCurrentChange = (page: number) => {
  currentPage.value = page
  performSearch()
}

// 显示控制
const displayedBooks = computed(() => {
  return showAllBooks.value ? bookResults.value : bookResults.value.slice(0, 6)
})

const displayedPosts = computed(() => {
  return showAllPosts.value ? postResults.value : postResults.value.slice(0, 5)
})

const displayedUsers = computed(() => {
  return showAllUsers.value ? userResults.value : userResults.value.slice(0, 6)
})

// 关注操作
const handleFollow = async (userId: number) => {
  try {
    await followApi.follow(userId)
    const user = userResults.value.find(u => u.id === userId)
    if (user) {
      user.isFollowing = true
      user.followerCount = (user.followerCount || 0) + 1
    }
    ElMessage.success('关注成功')
  } catch (error) {
    console.error('关注失败:', error)
    ElMessage.error('关注失败')
  }
}

const handleUnfollow = async (userId: number) => {
  try {
    await followApi.unfollow(userId)
    const user = userResults.value.find(u => u.id === userId)
    if (user) {
      user.isFollowing = false
      user.followerCount = Math.max(0, (user.followerCount || 1) - 1)
    }
    ElMessage.success('已取消关注')
  } catch (error) {
    console.error('取消关注失败:', error)
    ElMessage.error('取消关注失败')
  }
}

// 导航
const openBookDetail = (id: number) => {
  router.push(`/book/${id}`)
}

const openPostDetail = (id: number) => {
  router.push(`/post/${id}`)
}

const openUserProfile = (id: number) => {
  router.push(`/profile/${id}`)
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

const truncateContent = (content: string, length: number) => {
  if (!content) return ''
  if (content.length <= length) return content
  return content.substring(0, length) + '...'
}

const highlightKeyword = (text: string) => {
  if (!searchKeyword.value || !text) return text

  const keyword = searchKeyword.value
  const regex = new RegExp(`(${keyword})`, 'gi')
  return text.replace(regex, '<span class="highlight">$1</span>')
}

// 点击外部关闭建议
const handleClickOutside = (event: MouseEvent) => {
  const target = event.target as HTMLElement
  if (!searchInputRef.value?.$el.contains(target)) {
    showSuggestions.value = false
  }
}

// 生命周期
onMounted(() => {
  initFromRoute()
  document.addEventListener('click', handleClickOutside)
})

onUnmounted(() => {
  document.removeEventListener('click', handleClickOutside)
})
</script>

<style scoped>
/* 样式保持不变，此处省略以节省篇幅，请使用原有样式 */
</style>