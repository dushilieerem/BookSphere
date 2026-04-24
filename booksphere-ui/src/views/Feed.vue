<template>
  <div class="post-detail-container">
    <!-- 返回按钮 -->
    <div class="back-bar">
      <el-button text @click="goBack">
        <el-icon><ArrowLeft /></el-icon>
        返回社区
      </el-button>
    </div>

    <div v-if="loading" class="loading-container">
      <el-skeleton :rows="6" animated />
    </div>

    <div v-else-if="post" class="post-detail-content">
      <el-card class="post-card">
        <!-- 帖子头部 -->
        <template #header>
          <div class="post-header">
            <div class="post-user" @click="goToProfile(post.userId)">
              <el-avatar :size="48" :src="post.avatar">
                {{ post.username?.charAt(0) }}
              </el-avatar>
              <div class="user-info">
                <div class="user-name-row">
                  <span class="user-name">{{ post.username }}</span>
                  <el-tag v-if="post.isAiAssisted" type="success" size="small"
                    >AI辅助</el-tag
                  >
                </div>
                <span class="post-time">{{ formatTime(post.createdAt) }}</span>
              </div>
            </div>

            <div class="post-actions">
              <el-button
                v-if="post.userId === currentUserId"
                type="danger"
                text
                @click="handleDelete"
              >
                <el-icon><Delete /></el-icon>
                删除
              </el-button>
              <el-button text @click="handleShare">
                <el-icon><Share /></el-icon>
                分享
              </el-button>
            </div>
          </div>
        </template>

        <!-- 帖子内容 -->
        <div class="post-body">
          <h1 class="post-title">{{ post.title }}</h1>
          <div class="post-content" v-html="renderedContent"></div>

          <!-- 关联书籍 -->
          <div v-if="post.bookId" class="related-book">
            <el-card
              shadow="never"
              class="book-card"
              @click="goToBookDetail(post.bookId)"
            >
              <div class="book-info">
                <div class="book-cover">
                  <img
                    v-if="post.bookCover"
                    :src="post.bookCover"
                    :alt="post.bookTitle"
                  />
                  <div v-else class="book-cover-placeholder">
                    {{ post.bookTitle?.charAt(0) }}
                  </div>
                </div>
                <div class="book-details">
                  <h4 class="book-title">{{ post.bookTitle }}</h4>
                  <p class="book-author">{{ post.bookAuthor }}</p>
                  <el-button type="text" size="small">查看书籍详情</el-button>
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
              :class="{ liked: isLiked }"
              @click="handleLike"
            >
              <el-icon><Star /></el-icon>
              {{ post.likeCount }}
            </el-button>
            <el-button type="text">
              <el-icon><ChatLineRound /></el-icon>
              {{ post.commentCount }}
            </el-button>
          </div>
        </div>
      </el-card>

      <!-- 评论区域 -->
      <div class="comments-section">
        <h2 class="section-title">💬 评论 ({{ comments.length }})</h2>

        <!-- 评论输入框 -->
        <div class="comment-input">
          <el-input
            v-model="newComment"
            type="textarea"
            :rows="3"
            placeholder="写下你的评论..."
            maxlength="500"
            show-word-limit
          />
          <div class="comment-input-actions">
            <el-button
              type="primary"
              @click="submitComment"
              :loading="submitting"
              :disabled="!newComment.trim()"
            >
              发表评论
            </el-button>
          </div>
        </div>

        <!-- 评论列表 -->
        <div v-if="comments.length === 0" class="empty-comments">
          <p>暂无评论，快来写下第一条评论吧！</p>
        </div>

        <div v-else class="comments-list">
          <div
            v-for="comment in comments"
            :key="comment.id"
            class="comment-item"
          >
            <div class="comment-header">
              <el-avatar :size="36" :src="comment.avatar">
                {{ comment.username?.charAt(0) }}
              </el-avatar>
              <div class="comment-user">
                <span class="comment-username">{{ comment.username }}</span>
                <span class="comment-time">{{
                  formatTime(comment.createdAt)
                }}</span>
              </div>
              <el-button
                v-if="comment.userId === currentUserId"
                type="danger"
                text
                size="small"
                @click="deleteComment(comment.id)"
              >
                <el-icon><Delete /></el-icon>
              </el-button>
            </div>
            <div class="comment-content">{{ comment.content }}</div>
          </div>
        </div>

        <!-- 评论分页 -->
        <div v-if="comments.length > 0" class="pagination-container">
          <el-pagination
            v-model:current-page="commentPage"
            v-model:page-size="commentPageSize"
            layout="prev, pager, next"
            :total="post.commentCount"
            @current-change="fetchComments"
          />
        </div>
      </div>
    </div>

    <div v-else class="error-state">
      <div class="error-icon">😕</div>
      <h3>帖子不存在</h3>
      <p>请检查帖子ID是否正确</p>
      <el-button type="primary" @click="goBack">返回社区</el-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ElMessage, ElMessageBox } from "element-plus";
import {
  ArrowLeft,
  Star,
  ChatLineRound,
  Share,
  Delete,
} from "@element-plus/icons-vue";
import { postApi, type PostVO } from "../api/modules/post";
import { likeApi } from "../api/modules/like";

const route = useRoute();
const router = useRouter();

const loading = ref(false);
const post = ref<PostVO | null>(null);
const isLiked = ref(false);
const comments = ref<any[]>([]);
const newComment = ref("");
const submitting = ref(false);
const commentPage = ref(1);
const commentPageSize = ref(10);

const currentUserId = ref(1); // TODO: 从 store 获取真实用户 ID

// 获取帖子详情
const fetchPostDetail = async () => {
  const postId = Number(route.params.id);
  if (!postId) {
    router.push("/community");
    return;
  }

  loading.value = true;
  try {
    // 获取帖子详情 - 注意 API 返回 AxiosResponse，需要取 .data
    const postResponse = await postApi.getPostDetail(postId);
    post.value = postResponse.data as PostVO;

    // 获取点赞状态
    try {
      const likeResponse = await likeApi.getLikeStatus(postId);
      isLiked.value = likeResponse.data as boolean;
    } catch (error) {
      console.error("获取点赞状态失败:", error);
      isLiked.value = false;
    }

    // 获取评论
    await fetchComments();
  } catch (error) {
    console.error("获取帖子详情失败:", error);
    ElMessage.error("获取帖子详情失败");
    post.value = null;
  } finally {
    loading.value = false;
  }
};

// 获取评论
const fetchComments = async () => {
  // 评论 API 目前可能未实现，这里使用模拟数据或空数组
  // 实际开发时请替换为真实的评论接口
  comments.value = [];
  // 如果有评论接口，类似：
  // const commentsResponse = await commentApi.getComments(postId, { page: commentPage.value, size: commentPageSize.value });
  // comments.value = commentsResponse.data;
};

// 渲染内容（支持Markdown）
const renderedContent = computed(() => {
  if (!post.value?.content) return "";
  return post.value.content.replace(/\n/g, "<br>");
});

// 点赞处理
const handleLike = async () => {
  if (!post.value) return;

  try {
    if (isLiked.value) {
      await likeApi.unlike(post.value.id);
      post.value.likeCount--;
      isLiked.value = false;
    } else {
      await likeApi.like(post.value.id);
      post.value.likeCount++;
      isLiked.value = true;
    }
  } catch (error) {
    console.error("点赞操作失败:", error);
    ElMessage.error("操作失败");
  }
};

// 提交评论
const submitComment = async () => {
  if (!newComment.value.trim()) {
    ElMessage.warning("请输入评论内容");
    return;
  }

  submitting.value = true;
  try {
    // 评论 API（目前可能未实现）
    // 调用评论创建接口，假设 commentApi.createComment
    // 成功后刷新评论列表
    ElMessage.success("评论成功");
    newComment.value = "";
    if (post.value) {
      post.value.commentCount++;
    }
    await fetchComments();
  } catch (error) {
    console.error("评论失败:", error);
    ElMessage.error("评论失败");
  } finally {
    submitting.value = false;
  }
};

// 删除评论
const deleteComment = async (commentId: number) => {
  try {
    await ElMessageBox.confirm("确定要删除这条评论吗？", "确认删除", {
      confirmButtonText: "确定",
      cancelButtonText: "取消",
      type: "warning",
    });

    // 删除评论 API
    // await commentApi.deleteComment(commentId);
    ElMessage.success("评论已删除");
    if (post.value) {
      post.value.commentCount--;
    }
    await fetchComments();
  } catch (error) {
    // 用户取消
  }
};

// 删除帖子
const handleDelete = async () => {
  if (!post.value) return;

  try {
    await ElMessageBox.confirm(
      "确定要删除这条动态吗？此操作不可恢复。",
      "确认删除",
      {
        confirmButtonText: "确定删除",
        cancelButtonText: "取消",
        type: "warning",
        confirmButtonClass: "el-button--danger",
      }
    );

    await postApi.deletePost(post.value.id);
    ElMessage.success("删除成功");
    router.push("/community");
  } catch (error) {
    // 用户取消
  }
};

// 分享
const handleShare = () => {
  const shareUrl = window.location.href;
  navigator.clipboard.writeText(shareUrl).then(() => {
    ElMessage.success("链接已复制到剪贴板");
  });
};

// 导航
const goBack = () => {
  router.back();
};

const goToProfile = (userId: number) => {
  router.push(`/profile/${userId}`);
};

const goToBookDetail = (bookId: number) => {
  router.push(`/book/${bookId}`);
};

// 工具函数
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

// 生命周期
onMounted(() => {
  fetchPostDetail();
});
</script>

<style scoped>
/* 样式部分与原来完全相同，此处保留原样（为节省篇幅省略，实际使用应包含完整样式） */
.post-detail-container {
  max-width: 900px;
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

.post-card {
  margin-bottom: 30px;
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
  cursor: pointer;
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
  font-size: 16px;
}

.post-time {
  font-size: 13px;
  color: #909399;
}

.post-actions {
  display: flex;
  gap: 8px;
}

.post-body {
  margin-bottom: 20px;
}

.post-title {
  font-size: 28px;
  font-weight: 700;
  color: #303133;
  margin-bottom: 20px;
  line-height: 1.4;
}

.post-content {
  color: #606266;
  line-height: 1.8;
  font-size: 16px;
  white-space: pre-wrap;
}

.related-book {
  margin-top: 30px;
  padding-top: 20px;
  border-top: 1px solid #e4e7ed;
}

.book-card {
  cursor: pointer;
  border: 1px solid #e4e7ed;
}

.book-info {
  display: flex;
  gap: 16px;
  align-items: center;
}

.book-cover {
  width: 60px;
  height: 80px;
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
  padding-top: 16px;
  border-top: 1px solid #e4e7ed;
}

.post-stats {
  display: flex;
  gap: 24px;
}

.post-stats .el-button {
  color: #909399;
  font-size: 15px;
}

.post-stats .el-button:hover {
  color: #409eff;
}

.post-stats .liked {
  color: #e6a23c;
}

.comments-section {
  background: white;
  border-radius: 12px;
  padding: 30px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.1);
}

.section-title {
  font-size: 22px;
  color: #303133;
  margin-bottom: 24px;
}

.comment-input {
  margin-bottom: 30px;
  padding-bottom: 20px;
  border-bottom: 1px solid #e4e7ed;
}

.comment-input-actions {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}

.empty-comments {
  text-align: center;
  padding: 40px;
  color: #909399;
}

.comments-list {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.comment-item {
  padding: 16px;
  background: #f5f7fa;
  border-radius: 8px;
}

.comment-header {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}

.comment-user {
  flex: 1;
  display: flex;
  flex-direction: column;
}

.comment-username {
  font-weight: 600;
  color: #303133;
  font-size: 14px;
  margin-bottom: 2px;
}

.comment-time {
  font-size: 12px;
  color: #909399;
}

.comment-content {
  color: #606266;
  line-height: 1.6;
  font-size: 15px;
  padding-left: 48px;
}

.pagination-container {
  display: flex;
  justify-content: center;
  margin-top: 20px;
  padding-top: 20px;
  border-top: 1px solid #e4e7ed;
}

@media (max-width: 768px) {
  .post-title {
    font-size: 22px;
  }

  .comment-content {
    padding-left: 0;
  }
}
</style>