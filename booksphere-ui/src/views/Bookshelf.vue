<template>
  <div class="bookshelf-container">
    <!-- 页面头部 -->
    <div class="page-header">
      <h1 class="page-title">📖 我的书架</h1>
      <p class="page-subtitle">管理您的电子书收藏，开启智能阅读之旅</p>
    </div>

    <!-- 操作工具栏 -->
    <div class="action-toolbar">
      <div class="toolbar-left">
        <el-button type="primary" @click="showUploadDialog = true">
          <el-icon><Upload /></el-icon>
          上传新书
        </el-button>
        <el-button @click="refreshBooks">
          <el-icon><Refresh /></el-icon>
          刷新列表
        </el-button>
      </div>

      <div class="toolbar-right">
        <el-input
          v-model="searchKeyword"
          placeholder="搜索书籍..."
          style="width: 300px"
          @keyup.enter="handleSearch"
        >
          <template #prefix>
            <el-icon><Search /></el-icon>
          </template>
        </el-input>

        <el-select
          v-model="filterStatus"
          placeholder="筛选状态"
          style="width: 120px"
        >
          <el-option label="全部" value="all" />
          <el-option label="已解析" value="2" />
          <el-option label="解析中" value="1" />
          <el-option label="未解析" value="0" />
          <el-option label="解析失败" value="3" />
        </el-select>

        <el-select v-model="sortBy" placeholder="排序方式" style="width: 120px">
          <el-option label="最新上传" value="newest" />
          <el-option label="最早上传" value="oldest" />
          <el-option label="书名 A-Z" value="title_asc" />
          <el-option label="书名 Z-A" value="title_desc" />
        </el-select>
      </div>
    </div>

    <!-- 书籍列表 -->
    <div class="books-list">
      <div v-if="loading" class="loading-container">
        <el-skeleton :rows="6" animated />
      </div>

      <div v-else-if="filteredBooks.length === 0" class="empty-state">
        <div class="empty-icon">📚</div>
        <h3>书架空空如也</h3>
        <p>上传您的第一本电子书，开始智能阅读体验</p>
        <el-button type="primary" @click="showUploadDialog = true">
          <el-icon><Upload /></el-icon>
          上传第一本书
        </el-button>
      </div>

      <div v-else class="books-grid">
        <div v-for="book in filteredBooks" :key="book.id" class="book-card">
          <div class="book-card-inner">
            <!-- 书籍封面 -->
            <div class="book-cover" @click="openBookDetail(book.id)">
              <img
                v-if="book.coverUrl"
                :src="book.coverUrl"
                :alt="book.title"
              />
              <div v-else class="book-cover-placeholder">
                <span class="cover-text">{{ book.title.charAt(0) }}</span>
              </div>
              <div class="book-status">
                <el-tag
                  v-if="book.parseStatus === 2"
                  type="success"
                  size="small"
                  >已解析</el-tag
                >
                <el-tag
                  v-else-if="book.parseStatus === 1"
                  type="warning"
                  size="small"
                  >解析中</el-tag
                >
                <el-tag
                  v-else-if="book.parseStatus === 3"
                  type="danger"
                  size="small"
                  >解析失败</el-tag
                >
                <el-tag v-else type="info" size="small">未解析</el-tag>
              </div>
            </div>

            <!-- 书籍信息 -->
            <div class="book-info">
              <h3 class="book-title" @click="openBookDetail(book.id)">
                {{ book.title }}
              </h3>
              <p class="book-author">{{ book.author }}</p>

              <div class="book-meta">
                <span v-if="book.pageCount" class="meta-item">
                  <el-icon><Document /></el-icon>
                  {{ book.pageCount }} 页
                </span>
                <span v-if="book.fileSize" class="meta-item">
                  <el-icon><Folder /></el-icon>
                  {{ formatFileSize(book.fileSize) }}
                </span>
                <span class="meta-item">
                  <el-icon><Calendar /></el-icon>
                  {{ formatDate(book.createdAt) }}
                </span>
              </div>

              <div class="book-actions">
                <el-button
                  type="primary"
                  size="small"
                  plain
                  @click="openReader(book)"
                  :disabled="book.parseStatus !== 2"
                >
                  <el-icon><Reading /></el-icon>
                  阅读
                </el-button>

                <el-button
                  type="success"
                  size="small"
                  plain
                  @click="openChat(book)"
                  :disabled="book.parseStatus !== 2"
                >
                  <el-icon><ChatDotRound /></el-icon>
                  问答
                </el-button>

                <el-dropdown @command="handleBookCommand($event, book)">
                  <el-button type="info" size="small" plain>
                    <el-icon><More /></el-icon>
                    更多
                  </el-button>
                  <template #dropdown>
                    <el-dropdown-menu>
                      <el-dropdown-item command="detail">
                        <el-icon><InfoFilled /></el-icon>
                        详情
                      </el-dropdown-item>
                      <el-dropdown-item command="edit">
                        <el-icon><Edit /></el-icon>
                        编辑
                      </el-dropdown-item>
                      <el-dropdown-item command="share" divided>
                        <el-icon><Share /></el-icon>
                        分享
                      </el-dropdown-item>
                      <el-dropdown-item command="delete" class="danger-item">
                        <el-icon><Delete /></el-icon>
                        删除
                      </el-dropdown-item>
                    </el-dropdown-menu>
                  </template>
                </el-dropdown>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- 分页 -->
    <div v-if="filteredBooks.length > 0" class="pagination-container">
      <el-pagination
        v-model:current-page="currentPage"
        v-model:page-size="pageSize"
        :page-sizes="[12, 24, 48, 96]"
        layout="total, sizes, prev, pager, next, jumper"
        :total="filteredBooks.length"
        @size-change="handleSizeChange"
        @current-change="handleCurrentChange"
      />
    </div>

    <!-- 上传对话框 -->
    <el-dialog
      v-model="showUploadDialog"
      title="上传新书"
      width="600px"
      :before-close="handleUploadDialogClose"
    >
      <BookUpload @success="handleUploadSuccess" />
    </el-dialog>

    <!-- AI对话对话框 -->
    <AiChatDialog
      v-if="showChatDialog && activeBook"
      v-model="showChatDialog"
      :book="activeBook!"
      @open-reader="openReaderFromChat"
    />

    <!-- PDF阅读器对话框 -->
    <el-dialog
      v-model="showReaderDialog"
      :title="'📖 正在阅读 - ' + activeBook?.title"
      width="90%"
      fullscreen
      destroy-on-close
    >
      <PdfReader
        v-if="showReaderDialog && activeBook"
        :pdf-url="activeBook!.fileUrl"
        :initial-page="currentPageNumber"
      />
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from "vue";
import { useRouter } from "vue-router";
import { ElMessage, ElMessageBox } from "element-plus";
import {
  Upload,
  Refresh,
  Search,
  Document,
  Folder,
  Calendar,
  Reading,
  ChatDotRound,
  More,
  InfoFilled,
  Edit,
  Share,
  Delete,
} from "@element-plus/icons-vue";
import BookUpload from "../components/BookUpload.vue";
import AiChatDialog from "../components/AiChatDialog.vue";
import PdfReader from "../components/PdfReader.vue";
import { bookApi, type Book } from "../api/modules/book";

const router = useRouter();

// 状态
const loading = ref(false);
const books = ref<Book[]>([]);
const searchKeyword = ref("");
const filterStatus = ref("all");
const sortBy = ref("newest");
const currentPage = ref(1);
const pageSize = ref(12);

// 对话框状态
const showUploadDialog = ref(false);
const showChatDialog = ref(false);
const showReaderDialog = ref(false);
const activeBook = ref<Book | null>(null);
const currentPageNumber = ref(1);

// 获取书籍列表
const fetchBooks = async () => {
  loading.value = true;
  try {
    const response = await bookApi.getBookList();
    // 安全提取数据（兼容 AxiosResponse 包装）
    books.value = (response as any).data ? (response as any).data : response;
  } catch (error) {
    console.error("获取书籍列表失败:", error);
    ElMessage.error("获取书籍列表失败");
  } finally {
    loading.value = false;
  }
};

// 刷新书籍列表
const refreshBooks = () => {
  fetchBooks();
};

// 搜索处理
const handleSearch = () => {
  currentPage.value = 1;
};

// 过滤和排序书籍
const filteredBooks = computed(() => {
  let result = [...books.value];

  // 搜索过滤
  if (searchKeyword.value) {
    const keyword = searchKeyword.value.toLowerCase();
    result = result.filter(
      (book) =>
        book.title.toLowerCase().includes(keyword) ||
        book.author.toLowerCase().includes(keyword),
    );
  }

  // 状态过滤
  if (filterStatus.value !== "all") {
    result = result.filter(
      (book) => book.parseStatus === parseInt(filterStatus.value),
    );
  }

  // 排序
  switch (sortBy.value) {
    case "newest":
      result.sort(
        (a, b) =>
          new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime(),
      );
      break;
    case "oldest":
      result.sort(
        (a, b) =>
          new Date(a.createdAt).getTime() - new Date(b.createdAt).getTime(),
      );
      break;
    case "title_asc":
      result.sort((a, b) => a.title.localeCompare(b.title));
      break;
    case "title_desc":
      result.sort((a, b) => b.title.localeCompare(a.title));
      break;
  }

  return result;
});

const handleSizeChange = (size: number) => {
  pageSize.value = size;
  currentPage.value = 1;
};

const handleCurrentChange = (page: number) => {
  currentPage.value = page;
};

// 书籍操作
const openBookDetail = (id: number) => {
  router.push(`/book/${id}`);
};

const openReader = (book: Book) => {
  activeBook.value = book;
  currentPageNumber.value = 1;
  showReaderDialog.value = true;
};

const openChat = (book: Book) => {
  activeBook.value = book;
  showChatDialog.value = true;
};

// 修复参数类型：组件期望 (page: string) => void
const openReaderFromChat = (page: string) => {
  if (activeBook.value) {
    // 将字符串转为数字（若需要传递数字页码）
    const pageNum = parseInt(page, 10);
    currentPageNumber.value = isNaN(pageNum) ? 1 : pageNum;
    showChatDialog.value = false;
    showReaderDialog.value = true;
  }
};

const handleBookCommand = async (command: string, book: Book) => {
  switch (command) {
    case "detail":
      openBookDetail(book.id);
      break;
    case "edit":
      handleEditBook();
      break;
    case "share":
      handleShareBook(book);
      break;
    case "delete":
      handleDeleteBook(book);
      break;
  }
};

const handleEditBook = () => {
  ElMessage.info("编辑功能开发中...");
};

const handleShareBook = (book: Book) => {
  const shareUrl = `${window.location.origin}/book/${book.id}`;
  navigator.clipboard
    .writeText(shareUrl)
    .then(() => {
      ElMessage.success("分享链接已复制到剪贴板");
    })
    .catch(() => {
      ElMessage.error("复制失败，请手动复制");
    });
};

const handleDeleteBook = async (book: Book) => {
  try {
    await ElMessageBox.confirm(
      `确定要删除《${book.title}》吗？此操作将删除书籍文件及所有相关数据，且不可恢复。`,
      "确认删除",
      {
        confirmButtonText: "确定删除",
        cancelButtonText: "取消",
        type: "warning",
        confirmButtonClass: "el-button--danger",
      },
    );

    await bookApi.deleteBook(book.id);
    ElMessage.success("书籍删除成功");
    fetchBooks();
  } catch (error) {
    // 用户取消删除
  }
};

// 上传成功处理
const handleUploadSuccess = () => {
  showUploadDialog.value = false;
  fetchBooks();
};

const handleUploadDialogClose = (done: () => void) => {
  ElMessageBox.confirm("确定要关闭上传窗口吗？未保存的内容将会丢失。", "提示", {
    confirmButtonText: "确定",
    cancelButtonText: "取消",
    type: "warning",
  })
    .then(() => {
      done();
    })
    .catch(() => {
      // 取消关闭
    });
};

// 工具函数
const formatDate = (dateString: string) => {
  const date = new Date(dateString);
  return date.toLocaleDateString();
};

const formatFileSize = (bytes: number) => {
  if (bytes === 0) return "0 B";
  const k = 1024;
  const sizes = ["B", "KB", "MB", "GB"];
  const i = Math.floor(Math.log(bytes) / Math.log(k));
  return parseFloat((bytes / Math.pow(k, i)).toFixed(2)) + " " + sizes[i];
};

// 生命周期
onMounted(() => {
  fetchBooks();
});
</script>

<style scoped>
.bookshelf-container {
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

.action-toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 30px;
  padding: 20px;
  background: white;
  border-radius: 12px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.1);
}

.toolbar-left,
.toolbar-right {
  display: flex;
  align-items: center;
  gap: 12px;
}

.books-list {
  min-height: 500px;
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
  font-size: 80px;
  margin-bottom: 24px;
}

.empty-state h3 {
  font-size: 24px;
  color: #303133;
  margin-bottom: 12px;
}

.empty-state p {
  color: #909399;
  margin-bottom: 24px;
}

.books-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
  gap: 24px;
}

.book-card {
  background: white;
  border-radius: 12px;
  overflow: hidden;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.1);
  transition:
    transform 0.3s,
    box-shadow 0.3s;
}

.book-card:hover {
  transform: translateY(-5px);
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.15);
}

.book-card-inner {
  height: 100%;
  display: flex;
  flex-direction: column;
}

.book-cover {
  position: relative;
  height: 200px;
  background: #f5f7fa;
  cursor: pointer;
  overflow: hidden;
}

.book-cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 0.3s;
}

.book-cover:hover img {
  transform: scale(1.05);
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
  font-size: 72px;
  font-weight: 800;
  color: white;
  opacity: 0.8;
}

.book-status {
  position: absolute;
  top: 12px;
  right: 12px;
}

.book-info {
  padding: 20px;
  flex: 1;
  display: flex;
  flex-direction: column;
}

.book-title {
  font-size: 18px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 8px;
  cursor: pointer;
  transition: color 0.3s;
  overflow: hidden;
  text-overflow: ellipsis;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  line-clamp: 2; /* 标准属性，兼容性提示修复 */
  -webkit-box-orient: vertical;
}

.book-title:hover {
  color: #409eff;
}

.book-author {
  color: #909399;
  font-size: 14px;
  margin-bottom: 16px;
}

.book-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 20px;
  padding-bottom: 20px;
  border-bottom: 1px solid #e4e7ed;
}

.meta-item {
  display: flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  color: #909399;
}

.book-actions {
  display: flex;
  gap: 8px;
  margin-top: auto;
}

.pagination-container {
  display: flex;
  justify-content: center;
  margin-top: 40px;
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
  .books-grid {
    grid-template-columns: repeat(auto-fill, minmax(250px, 1fr));
  }

  .action-toolbar {
    flex-direction: column;
    gap: 20px;
    align-items: stretch;
  }

  .toolbar-left,
  .toolbar-right {
    justify-content: center;
  }
}

@media (max-width: 768px) {
  .books-grid {
    grid-template-columns: 1fr;
  }

  .toolbar-right {
    flex-direction: column;
    align-items: stretch;
  }

  .toolbar-right .el-input,
  .toolbar-right .el-select {
    width: 100% !important;
  }
}
</style>
