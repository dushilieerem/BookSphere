<template>
  <div class="reader-container">
    <!-- 顶部工具栏 -->
    <div class="reader-toolbar">
      <div class="toolbar-left">
        <el-button text @click="goBack">
          <el-icon><ArrowLeft /></el-icon>
          返回
        </el-button>
        <span class="toolbar-title">{{ book?.title || "阅读器" }}</span>
      </div>

      <div class="toolbar-center">
        <div class="page-controls">
          <el-button-group>
            <el-button :disabled="currentPage <= 1" @click="prevPage">
              <el-icon><ArrowLeft /></el-icon>
              上一页
            </el-button>
            <el-button :disabled="currentPage >= totalPages" @click="nextPage">
              下一页
              <el-icon><ArrowRight /></el-icon>
            </el-button>
          </el-button-group>
          <span class="page-info">{{ currentPage }} / {{ totalPages }}</span>
        </div>
      </div>

      <div class="toolbar-right">
        <el-button-group>
          <el-button @click="zoomOut" :disabled="scale <= 0.5">
            <el-icon><ZoomOut /></el-icon>
          </el-button>
          <el-button @click="zoomIn" :disabled="scale >= 3">
            <el-icon><ZoomIn /></el-icon>
          </el-button>
        </el-button-group>
        <span class="zoom-info">{{ Math.round(scale * 100) }}%</span>

        <el-button
          type="primary"
          plain
          @click="openChat"
          :disabled="book?.parseStatus !== 2"
        >
          <el-icon><ChatDotRound /></el-icon>
          AI 问答
        </el-button>
      </div>
    </div>

    <!-- PDF 阅读区域 -->
    <div
      class="reader-content"
      v-loading="isLoading"
      element-loading-text="正在加载书籍..."
    >
      <div class="pdf-wrapper">
        <PdfReader
          v-if="book?.fileUrl"
          :pdf-url="book.fileUrl"
          :initial-page="currentPage"
          @page-change="handlePageChange"
          @loaded="handleLoaded"
          ref="pdfReaderRef"
        />
      </div>
    </div>

    <!-- 侧边栏 - 目录/书签 -->
    <div class="reader-sidebar" v-if="showSidebar">
      <div class="sidebar-header">
        <h3>{{ sidebarMode === "toc" ? "📑 目录" : "🔖 书签" }}</h3>
        <el-button text @click="showSidebar = false">
          <el-icon><Close /></el-icon>
        </el-button>
      </div>
      <div class="sidebar-tabs">
        <el-radio-group v-model="sidebarMode" size="small">
          <el-radio-button label="toc">目录</el-radio-button>
          <el-radio-button label="bookmark">书签</el-radio-button>
        </el-radio-group>
      </div>
      <div class="sidebar-content">
        <!-- 目录 -->
        <div v-if="sidebarMode === 'toc'" class="toc-list">
          <div v-if="tocItems.length === 0" class="empty-sidebar">
            暂无目录信息
          </div>
          <div
            v-for="item in tocItems"
            :key="item.page"
            class="toc-item"
            :class="{ active: item.page === currentPage }"
            @click="goToPage(item.page)"
          >
            <span class="toc-title">{{ item.title }}</span>
            <span class="toc-page">{{ item.page }}</span>
          </div>
        </div>

        <!-- 书签 -->
        <div v-else class="bookmark-list">
          <div v-if="bookmarks.length === 0" class="empty-sidebar">
            暂无书签，阅读时可添加书签
          </div>
          <div
            v-for="bookmark in bookmarks"
            :key="bookmark.page"
            class="bookmark-item"
            @click="goToPage(bookmark.page)"
          >
            <div class="bookmark-info">
              <span class="bookmark-page">第 {{ bookmark.page }} 页</span>
              <span class="bookmark-time">{{ bookmark.createdAt }}</span>
            </div>
            <el-button
              text
              type="danger"
              size="small"
              @click.stop="removeBookmark(bookmark.page)"
            >
              <el-icon><Delete /></el-icon>
            </el-button>
          </div>
        </div>
      </div>
    </div>

    <!-- AI 对话对话框 -->
    <AiChatDialog
      v-if="showChatDialog && book"
      v-model="showChatDialog"
      :book="book"
      @open-reader="goToPageFromChat"
    />
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, onUnmounted } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ElMessage } from "element-plus";
import {
  ArrowLeft,
  ArrowRight,
  ZoomIn,
  ZoomOut,
  ChatDotRound,
  Close,
  Delete,
} from "@element-plus/icons-vue";
import PdfReader from "../components/PdfReader.vue";
import AiChatDialog from "../components/AiChatDialog.vue";
import { bookApi, type Book } from "../api/modules/book";

const route = useRoute();
const router = useRouter();

const book = ref<Book | null>(null);
const isLoading = ref(true);
const currentPage = ref(1);
const totalPages = ref(0);
const scale = ref(1.2);
const showSidebar = ref(false);
const sidebarMode = ref<"toc" | "bookmark">("toc");
const showChatDialog = ref(false);

// 目录项
const tocItems = ref<Array<{ title: string; page: number }>>([]);

// 书签
const bookmarks = ref<Array<{ page: number; createdAt: string }>>([]);

// 键盘快捷键
const handleKeydown = (e: KeyboardEvent) => {
  switch (e.key) {
    case "ArrowLeft":
      prevPage();
      break;
    case "ArrowRight":
      nextPage();
      break;
    case "t":
    case "T":
      showSidebar.value = !showSidebar.value;
      break;
    case "b":
    case "B":
      showSidebar.value = true;
      sidebarMode.value = "bookmark";
      break;
    case "Escape":
      showSidebar.value = false;
      showChatDialog.value = false;
      break;
  }
};

// 加载书籍
const loadBook = async () => {
  const bookId = Number(route.params.id);
  if (!bookId) {
    ElMessage.error("无效的书籍ID");
    router.push("/bookshelf");
    return;
  }

  isLoading.value = true;
  try {
    book.value = await bookApi.getBookDetail(bookId);

    // 从路由参数获取初始页码
    const pageParam = route.query.page;
    if (pageParam) {
      currentPage.value = parseInt(pageParam as string) || 1;
    }

    // 加载本地存储的书签
    const savedBookmarks = localStorage.getItem(`bookmarks_${bookId}`);
    if (savedBookmarks) {
      bookmarks.value = JSON.parse(savedBookmarks);
    }

    // 模拟目录数据（实际应从后端获取）
    tocItems.value = [
      { title: "第一章", page: 1 },
      { title: "第二章", page: 20 },
      { title: "第三章", page: 45 },
      { title: "第四章", page: 70 },
      { title: "第五章", page: 95 },
    ];
  } catch (error) {
    console.error("加载书籍失败:", error);
    ElMessage.error("加载书籍失败");
  } finally {
    isLoading.value = false;
  }
};

// 页面导航
const prevPage = () => {
  if (currentPage.value > 1) {
    currentPage.value--;
    saveReadingProgress();
  }
};

const nextPage = () => {
  if (currentPage.value < totalPages.value) {
    currentPage.value++;
    saveReadingProgress();
  }
};

const goToPage = (page: number) => {
  if (page >= 1 && page <= totalPages.value) {
    currentPage.value = page;
    saveReadingProgress();
  }
};

// 缩放
const zoomIn = () => {
  if (scale.value < 3) {
    scale.value = Math.round((scale.value + 0.1) * 10) / 10;
  }
};

const zoomOut = () => {
  if (scale.value > 0.5) {
    scale.value = Math.round((scale.value - 0.1) * 10) / 10;
  }
};

// 保存阅读进度
const saveReadingProgress = () => {
  if (book.value) {
    localStorage.setItem(
      `reading_progress_${book.value.id}`,
      JSON.stringify({
        page: currentPage.value,
        scale: scale.value,
        timestamp: new Date().toISOString(),
      }),
    );
  }
};

// AI 对话跳转
const goToPageFromChat = (page: string) => {
  const pageNum = parseInt(page, 10);
  if (!isNaN(pageNum) && pageNum >= 1 && pageNum <= totalPages.value) {
    currentPage.value = pageNum;
    saveReadingProgress();
  }
};

// 书签管理
const removeBookmark = (page: number) => {
  bookmarks.value = bookmarks.value.filter((b) => b.page !== page);
  saveBookmarks();
  ElMessage.success("已删除书签");
};

const saveBookmarks = () => {
  if (book.value) {
    localStorage.setItem(
      `bookmarks_${book.value.id}`,
      JSON.stringify(bookmarks.value),
    );
  }
};

// 处理事件
const handlePageChange = (page: number) => {
  currentPage.value = page;
};

const handleLoaded = (numPages: number) => {
  totalPages.value = numPages;
  isLoading.value = false;
};

// AI 对话
const openChat = () => {
  showChatDialog.value = true;
};

// 导航
const goBack = () => {
  saveReadingProgress();
  router.back();
};

// 生命周期
onMounted(() => {
  loadBook();
  document.addEventListener("keydown", handleKeydown);
});

onUnmounted(() => {
  document.removeEventListener("keydown", handleKeydown);
  saveReadingProgress();
});
</script>

<style scoped>
.reader-container {
  display: flex;
  flex-direction: column;
  height: 100vh;
  background-color: #f0f2f5;
  position: relative;
}

.reader-toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 8px 20px;
  background: white;
  border-bottom: 1px solid #dcdfe6;
  box-shadow: 0 2px 4px rgba(0, 0, 0, 0.05);
  z-index: 100;
  flex-shrink: 0;
}

.toolbar-left,
.toolbar-center,
.toolbar-right {
  display: flex;
  align-items: center;
  gap: 12px;
}

.toolbar-title {
  font-weight: 600;
  color: #303133;
  font-size: 16px;
  max-width: 300px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.page-controls {
  display: flex;
  align-items: center;
  gap: 12px;
}

.page-info {
  font-size: 14px;
  color: #606266;
  font-weight: 500;
  min-width: 80px;
  text-align: center;
}

.zoom-info {
  font-size: 14px;
  color: #606266;
  font-weight: 500;
  min-width: 50px;
}

.reader-content {
  flex: 1;
  overflow: auto;
  padding: 20px;
  display: flex;
  justify-content: center;
  background: #e8e8e8;
}

.pdf-wrapper {
  max-width: 100%;
  box-shadow: 0 4px 16px rgba(0, 0, 0, 0.15);
}

.reader-sidebar {
  position: fixed;
  top: 60px;
  left: 0;
  width: 300px;
  height: calc(100vh - 60px);
  background: white;
  box-shadow: 2px 0 8px rgba(0, 0, 0, 0.1);
  z-index: 90;
  display: flex;
  flex-direction: column;
  animation: slideIn 0.2s ease;
}

@keyframes slideIn {
  from {
    transform: translateX(-100%);
  }
  to {
    transform: translateX(0);
  }
}

.sidebar-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 16px 20px;
  border-bottom: 1px solid #e4e7ed;
}

.sidebar-header h3 {
  margin: 0;
  font-size: 18px;
  color: #303133;
}

.sidebar-tabs {
  padding: 12px 20px;
  border-bottom: 1px solid #e4e7ed;
}

.sidebar-content {
  flex: 1;
  overflow-y: auto;
  padding: 12px 0;
}

.empty-sidebar {
  text-align: center;
  padding: 40px 20px;
  color: #909399;
  font-size: 14px;
}

.toc-item,
.bookmark-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 10px 20px;
  cursor: pointer;
  transition: background-color 0.2s;
}

.toc-item:hover,
.bookmark-item:hover {
  background-color: #f5f7fa;
}

.toc-item.active {
  background-color: #ecf5ff;
  color: #409eff;
}

.toc-title {
  flex: 1;
  font-size: 14px;
  color: #303133;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.toc-page {
  font-size: 12px;
  color: #909399;
  margin-left: 12px;
}

.bookmark-info {
  display: flex;
  flex-direction: column;
}

.bookmark-page {
  font-size: 14px;
  color: #303133;
  margin-bottom: 4px;
}

.bookmark-time {
  font-size: 12px;
  color: #909399;
}

@media (max-width: 1024px) {
  .reader-toolbar {
    flex-wrap: wrap;
    gap: 8px;
    padding: 8px 12px;
  }

  .toolbar-center {
    order: 3;
    width: 100%;
    justify-content: center;
  }

  .reader-sidebar {
    width: 100%;
    top: 120px;
    height: calc(100vh - 120px);
  }
}
</style>
