<template>
  <div class="book-detail-container">
    <!-- 返回按钮 -->
    <div class="back-bar">
      <el-button text @click="goBack">
        <el-icon><ArrowLeft /></el-icon>
        返回
      </el-button>
    </div>

    <div v-if="loading" class="loading-container">
      <el-skeleton :rows="8" animated />
    </div>

    <div v-else-if="book" class="book-detail-content">
      <!-- 书籍基本信息区域 -->
      <div class="book-header">
        <div class="book-cover-section">
          <div class="book-cover">
            <img v-if="book.coverUrl" :src="book.coverUrl" :alt="book.title" />
            <div v-else class="book-cover-placeholder">
              <span class="cover-text">{{ book.title.charAt(0) }}</span>
            </div>
          </div>
        </div>

        <div class="book-info-section">
          <h1 class="book-title">{{ book.title }}</h1>
          <p class="book-author">{{ book.author }}</p>

          <div class="book-meta">
            <div class="meta-item">
              <el-icon><Document /></el-icon>
              <span>{{ book.pageCount || "未知" }} 页</span>
            </div>
            <div class="meta-item">
              <el-icon><Folder /></el-icon>
              <span>{{ formatFileSize(book.fileSize) }}</span>
            </div>
            <div class="meta-item">
              <el-icon><Calendar /></el-icon>
              <span>{{ formatDate(book.createdAt) }}</span>
            </div>
            <div class="meta-item">
              <el-tag v-if="book.parseStatus === 2" type="success"
                >已解析</el-tag
              >
              <el-tag v-else-if="book.parseStatus === 1" type="warning"
                >解析中</el-tag
              >
              <el-tag v-else-if="book.parseStatus === 3" type="danger"
                >解析失败</el-tag
              >
              <el-tag v-else type="info">未解析</el-tag>
            </div>
          </div>

          <div v-if="book.description" class="book-description">
            <h3>简介</h3>
            <p>{{ book.description }}</p>
          </div>

          <div class="book-actions">
            <el-button
              type="primary"
              size="large"
              @click="openReader"
              :disabled="book.parseStatus !== 2"
            >
              <el-icon><Reading /></el-icon>
              开始阅读
            </el-button>

            <el-button
              type="success"
              size="large"
              plain
              @click="openChat"
              :disabled="book.parseStatus !== 2"
            >
              <el-icon><ChatDotRound /></el-icon>
              AI 问答
            </el-button>

            <el-button type="warning" size="large" plain @click="shareBook">
              <el-icon><Share /></el-icon>
              分享
            </el-button>

            <el-button type="danger" size="large" plain @click="deleteBook">
              <el-icon><Delete /></el-icon>
              删除
            </el-button>
          </div>
        </div>
      </div>

      <!-- 书籍相关书评 -->
      <div class="book-posts-section">
        <div class="section-header">
          <h2>📝 相关书评</h2>
          <el-button type="text" @click="goToCreatePost">写书评</el-button>
        </div>

        <div v-if="bookPosts.length === 0" class="empty-posts">
          <p>暂无相关书评，快来写下第一篇书评吧！</p>
        </div>

        <div v-else class="posts-list">
          <el-card
            v-for="post in bookPosts"
            :key="post.id"
            class="post-card"
            shadow="hover"
            @click="openPostDetail(post.id)"
          >
            <div class="post-header">
              <el-avatar :size="32" :src="post.avatar">
                {{ post.username?.charAt(0) }}
              </el-avatar>
              <div class="post-user">
                <span class="post-username">{{ post.username }}</span>
                <span class="post-time">{{ formatTime(post.createdAt) }}</span>
              </div>
              <el-tag v-if="post.isAiAssisted" type="success" size="small"
                >AI辅助</el-tag
              >
            </div>
            <h4 class="post-title">{{ post.title }}</h4>
            <p class="post-content">{{ truncateContent(post.content, 200) }}</p>
            <div class="post-footer">
              <div class="post-stats">
                <span
                  ><el-icon><Star /></el-icon> {{ post.likeCount }}</span
                >
                <span
                  ><el-icon><ChatLineRound /></el-icon>
                  {{ post.commentCount }}</span
                >
              </div>
            </div>
          </el-card>
        </div>
      </div>

      <!-- AI对话对话框 -->
      <AiChatDialog
        v-if="showChatDialog && book"
        v-model="showChatDialog"
        :book="book"
        @open-reader="openReaderFromChat"
      />
    </div>

    <div v-else class="error-state">
      <div class="error-icon">😕</div>
      <h3>书籍不存在</h3>
      <p>请检查书籍ID是否正确</p>
      <el-button type="primary" @click="goBack">返回书架</el-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ElMessage, ElMessageBox } from "element-plus";
import {
  ArrowLeft,
  Document,
  Folder,
  Calendar,
  Reading,
  ChatDotRound,
  Share,
  Delete,
  Star,
  ChatLineRound,
} from "@element-plus/icons-vue";
import AiChatDialog from "../components/AiChatDialog.vue";
import { bookApi, type Book } from "../api/modules/book";
import { postApi, type PostVO } from "../api/modules/post";

const route = useRoute();
const router = useRouter();

const loading = ref(false);
const book = ref<Book | null>(null);
const bookPosts = ref<PostVO[]>([]);
const showChatDialog = ref(false);

// 获取书籍详情
const fetchBookDetail = async () => {
  const bookId = Number(route.params.id);
  if (!bookId) {
    return;
  }

  loading.value = true;
  try {
    book.value = await bookApi.getBookDetail(bookId);

    // 获取相关书评
    try {
      bookPosts.value = await postApi.getBookPosts(bookId, {
        page: 1,
        size: 10,
      });
    } catch (error) {
      console.error("获取相关书评失败:", error);
    }
  } catch (error) {
    console.error("获取书籍详情失败:", error);
    ElMessage.error("获取书籍详情失败");
  } finally {
    loading.value = false;
  }
};

// 导航
const goBack = () => {
  router.back();
};

const openReader = () => {
  if (book.value) {
    router.push(`/reader/${book.value.id}`);
  }
};

const openChat = () => {
  showChatDialog.value = true;
};

const openReaderFromChat = (page: string) => {
  if (book.value) {
    showChatDialog.value = false;
    router.push(`/reader/${book.value.id}?page=${page}`);
  }
};

const shareBook = () => {
  if (book.value) {
    const shareUrl = `${window.location.origin}/book/${book.value.id}`;
    navigator.clipboard.writeText(shareUrl).then(() => {
      ElMessage.success("分享链接已复制到剪贴板");
    });
  }
};

const deleteBook = async () => {
  if (!book.value) return;

  try {
    await ElMessageBox.confirm(
      `确定要删除《${book.value.title}》吗？此操作将删除书籍文件及所有相关数据，且不可恢复。`,
      "确认删除",
      {
        confirmButtonText: "确定删除",
        cancelButtonText: "取消",
        type: "warning",
        confirmButtonClass: "el-button--danger",
      },
    );

    await bookApi.deleteBook(book.value.id);
    ElMessage.success("书籍删除成功");
    router.push("/bookshelf");
  } catch (error) {
    // 用户取消删除
  }
};

const goToCreatePost = () => {
  if (book.value) {
    router.push(`/community?bookId=${book.value.id}`);
  }
};

const openPostDetail = (id: number) => {
  router.push(`/post/${id}`);
};

// 工具函数
const formatDate = (dateString: string) => {
  if (!dateString) return "";
  const date = new Date(dateString);
  return date.toLocaleDateString();
};

const formatFileSize = (bytes?: number) => {
  if (!bytes) return "未知";
  const k = 1024;
  const sizes = ["B", "KB", "MB", "GB"];
  const i = Math.floor(Math.log(bytes) / Math.log(k));
  return parseFloat((bytes / Math.pow(k, i)).toFixed(2)) + " " + sizes[i];
};

const formatTime = (time: string) => {
  const date = new Date(time);
  const now = new Date();
  const diff = now.getTime() - date.getTime();

  if (diff < 60000) return "刚刚";
  if (diff < 3600000) return `${Math.floor(diff / 60000)}分钟前`;
  if (diff < 86400000) return `${Math.floor(diff / 3600000)}小时前`;
  if (diff < 604800000) return `${Math.floor(diff / 86400000)}天前`;

  return date.toLocaleDateString();
};

const truncateContent = (content: string, length: number) => {
  if (!content) return "";
  if (content.length <= length) return content;
  return content.substring(0, length) + "...";
};

// 生命周期
onMounted(() => {
  fetchBookDetail();
});
</script>

<style scoped>
.book-detail-container {
  max-width: 1200px;
  margin: 0 auto;
  padding: 20px;
}

.back-bar {
  margin-bottom: 20px;
}

.loading-container,
.error-state {
  padding: 80px 20px;
  background: white;
  border-radius: 12px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.1);
  text-align: center;
}

.error-icon {
  font-size: 60px;
  margin-bottom: 20px;
}

.error-state h3 {
  font-size: 24px;
  color: #303133;
  margin-bottom: 12px;
}

.error-state p {
  color: #909399;
  margin-bottom: 24px;
}

.book-header {
  display: flex;
  gap: 40px;
  background: white;
  border-radius: 12px;
  padding: 40px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.1);
  margin-bottom: 30px;
}

.book-cover-section {
  flex-shrink: 0;
}

.book-cover {
  width: 240px;
  height: 340px;
  border-radius: 8px;
  overflow: hidden;
  background: #f5f7fa;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.15);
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
}

.cover-text {
  font-size: 80px;
  font-weight: 800;
  color: white;
  opacity: 0.8;
}

.book-info-section {
  flex: 1;
}

.book-title {
  font-size: 32px;
  font-weight: 700;
  color: #303133;
  margin-bottom: 8px;
}

.book-author {
  font-size: 18px;
  color: #909399;
  margin-bottom: 24px;
}

.book-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  margin-bottom: 24px;
  padding-bottom: 24px;
  border-bottom: 1px solid #e4e7ed;
}

.meta-item {
  display: flex;
  align-items: center;
  gap: 6px;
  color: #606266;
  font-size: 14px;
}

.book-description {
  margin-bottom: 30px;
}

.book-description h3 {
  font-size: 18px;
  color: #303133;
  margin-bottom: 12px;
}

.book-description p {
  color: #606266;
  line-height: 1.8;
  font-size: 15px;
}

.book-actions {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}

.book-posts-section {
  background: white;
  border-radius: 12px;
  padding: 30px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.1);
}

.section-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 24px;
}

.section-header h2 {
  font-size: 24px;
  color: #303133;
  margin: 0;
}

.empty-posts {
  text-align: center;
  padding: 40px;
  color: #909399;
}

.posts-list {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(350px, 1fr));
  gap: 20px;
}

.post-card {
  cursor: pointer;
  transition: transform 0.3s;
}

.post-card:hover {
  transform: translateY(-3px);
}

.post-header {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}

.post-user {
  flex: 1;
  display: flex;
  flex-direction: column;
}

.post-username {
  font-weight: 600;
  color: #303133;
}

.post-time {
  font-size: 12px;
  color: #909399;
}

.post-title {
  font-size: 18px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 12px;
}

.post-content {
  color: #606266;
  line-height: 1.6;
  margin-bottom: 16px;
}

.post-footer {
  display: flex;
  gap: 16px;
  color: #909399;
  font-size: 14px;
}

.post-footer span {
  display: flex;
  align-items: center;
  gap: 4px;
}

@media (max-width: 768px) {
  .book-header {
    flex-direction: column;
    align-items: center;
    text-align: center;
  }

  .book-cover {
    width: 180px;
    height: 260px;
  }

  .book-meta {
    justify-content: center;
  }

  .book-actions {
    justify-content: center;
  }
}
</style>
