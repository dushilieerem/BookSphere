<template>
  <div class="profile-container">
    <div v-if="loading" class="loading-container">
      <el-skeleton :rows="8" animated />
    </div>

    <div v-else-if="profileUser" class="profile-content">
      <!-- 个人信息头部 -->
      <div class="profile-header">
        <div class="profile-cover">
          <div class="profile-avatar-section">
            <el-avatar :size="100" :src="profileUser.avatar">
              {{ profileUser.nickname?.charAt(0) }}
            </el-avatar>
          </div>
        </div>

        <div class="profile-info-section">
          <div class="profile-main-info">
            <h1 class="profile-name">{{ profileUser.nickname }}</h1>
            <span class="profile-username">@{{ profileUser.username }}</span>

            <div v-if="isOwnProfile" class="profile-edit-btn">
              <el-button type="primary" plain @click="showEditDialog = true">
                <el-icon><Edit /></el-icon>
                编辑资料
              </el-button>
            </div>
            <div v-else class="profile-follow-btn">
              <el-button
                v-if="!isFollowing"
                type="primary"
                @click="handleFollow"
              >
                <el-icon><Plus /></el-icon>
                关注
              </el-button>
              <el-button v-else type="info" plain @click="handleUnfollow">
                已关注
              </el-button>
            </div>
          </div>

          <div class="profile-stats">
            <div class="stat-item" @click="showFollowers = true">
              <span class="stat-value">{{ followerCount }}</span>
              <span class="stat-label">粉丝</span>
            </div>
            <div class="stat-item" @click="showFollowing = true">
              <span class="stat-value">{{ followingCount }}</span>
              <span class="stat-label">关注</span>
            </div>
            <div class="stat-item">
              <span class="stat-value">{{ postCount }}</span>
              <span class="stat-label">书评</span>
            </div>
          </div>

          <p v-if="profileUser.bio" class="profile-bio">
            {{ profileUser.bio }}
          </p>

          <p v-if="profileUser.email" class="profile-email">
            <el-icon><Message /></el-icon>
            {{ profileUser.email }}
          </p>

          <p class="profile-join-date">
            <el-icon><Calendar /></el-icon>
            {{ formatDate(profileUser.createdAt) }} 加入
          </p>
        </div>
      </div>

      <!-- 用户动态标签页 -->
      <div class="profile-tabs">
        <el-tabs v-model="activeTab">
          <el-tab-pane label="📝 书评" name="posts">
            <div v-if="userPosts.length === 0" class="empty-tab">
              <p>暂无书评</p>
            </div>
            <div v-else class="posts-grid">
              <el-card
                v-for="post in userPosts"
                :key="post.id"
                class="post-card"
                shadow="hover"
                @click="goToPostDetail(post.id)"
              >
                <div class="post-header">
                  <el-tag v-if="post.isAiAssisted" type="success" size="small"
                    >AI辅助</el-tag
                  >
                </div>
                <h4 class="post-title">{{ post.title }}</h4>
                <p class="post-content">
                  {{ truncateContent(post.content, 150) }}
                </p>
                <div class="post-footer">
                  <span
                    ><el-icon><Star /></el-icon> {{ post.likeCount }}</span
                  >
                  <span
                    ><el-icon><ChatLineRound /></el-icon>
                    {{ post.commentCount }}</span
                  >
                  <span class="post-time">{{
                    formatTime(post.createdAt)
                  }}</span>
                </div>
              </el-card>
            </div>
          </el-tab-pane>

          <el-tab-pane label="📚 书架" name="bookshelf">
            <div v-if="userBooks.length === 0" class="empty-tab">
              <p>书架空空如也</p>
            </div>
            <div v-else class="books-grid">
              <div
                v-for="book in userBooks"
                :key="book.id"
                class="book-item"
                @click="goToBookDetail(book.id)"
              >
                <div class="book-cover">
                  <img
                    v-if="book.coverUrl"
                    :src="book.coverUrl"
                    :alt="book.title"
                  />
                  <div v-else class="book-cover-placeholder">
                    {{ book.title.charAt(0) }}
                  </div>
                </div>
                <div class="book-info">
                  <h4 class="book-title">{{ book.title }}</h4>
                  <p class="book-author">{{ book.author }}</p>
                </div>
              </div>
            </div>
          </el-tab-pane>

          <el-tab-pane label="❤️ 点赞" name="likes">
            <div v-if="likedPosts.length === 0" class="empty-tab">
              <p>暂无点赞</p>
            </div>
            <div v-else class="posts-grid">
              <el-card
                v-for="post in likedPosts"
                :key="post.id"
                class="post-card"
                shadow="hover"
                @click="goToPostDetail(post.id)"
              >
                <div class="post-header">
                  <span class="post-author">@{{ post.username }}</span>
                </div>
                <h4 class="post-title">{{ post.title }}</h4>
                <p class="post-content">
                  {{ truncateContent(post.content, 150) }}
                </p>
              </el-card>
            </div>
          </el-tab-pane>
        </el-tabs>
      </div>
    </div>

    <div v-else class="error-state">
      <div class="error-icon">😕</div>
      <h3>用户不存在</h3>
      <el-button type="primary" @click="goBack">返回</el-button>
    </div>

    <!-- 编辑资料对话框 -->
    <el-dialog v-model="showEditDialog" title="编辑个人资料" width="600px">
      <el-form
        ref="editFormRef"
        :model="editForm"
        :rules="editRules"
        label-width="80px"
      >
        <el-form-item label="昵称" prop="nickname">
          <el-input v-model="editForm.nickname" placeholder="请输入昵称" />
        </el-form-item>

        <el-form-item label="邮箱" prop="email">
          <el-input v-model="editForm.email" placeholder="请输入邮箱" />
        </el-form-item>

        <el-form-item label="简介" prop="bio">
          <el-input
            v-model="editForm.bio"
            type="textarea"
            :rows="4"
            placeholder="介绍一下自己..."
            maxlength="200"
            show-word-limit
          />
        </el-form-item>

        <el-form-item label="头像">
          <el-upload
            class="avatar-uploader"
            :show-file-list="false"
            :auto-upload="false"
            :on-change="handleAvatarChange"
          >
            <el-avatar :size="80" :src="editForm.avatar">
              {{ editForm.nickname?.charAt(0) }}
            </el-avatar>
            <p class="avatar-tip">点击更换头像</p>
          </el-upload>
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="showEditDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSaveProfile">
          保存
        </el-button>
      </template>
    </el-dialog>

    <!-- 关注列表对话框 -->
    <el-dialog v-model="showFollowers" title="粉丝列表" width="500px">
      <div v-if="followers.length === 0" class="empty-dialog">
        <p>暂无粉丝</p>
      </div>
      <div v-else class="user-list">
        <div v-for="user in followers" :key="user.id" class="user-list-item">
          <el-avatar :size="40" :src="user.avatar">
            {{ user.nickname?.charAt(0) }}
          </el-avatar>
          <div class="user-list-info">
            <span class="user-list-name">{{ user.nickname }}</span>
            <span class="user-list-bio">{{ user.bio || "暂无简介" }}</span>
          </div>
          <el-button size="small" @click="goToProfile(user.id)">查看</el-button>
        </div>
      </div>
    </el-dialog>

    <el-dialog v-model="showFollowing" title="关注列表" width="500px">
      <div v-if="following.length === 0" class="empty-dialog">
        <p>暂未关注任何人</p>
      </div>
      <div v-else class="user-list">
        <div v-for="user in following" :key="user.id" class="user-list-item">
          <el-avatar :size="40" :src="user.avatar">
            {{ user.nickname?.charAt(0) }}
          </el-avatar>
          <div class="user-list-info">
            <span class="user-list-name">{{ user.nickname }}</span>
            <span class="user-list-bio">{{ user.bio || "暂无简介" }}</span>
          </div>
          <el-button size="small" @click="goToProfile(user.id)">查看</el-button>
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ElMessage } from "element-plus"; // 移除未使用的 ElMessageBox
import type { FormInstance, FormRules } from "element-plus";
import {
  Edit,
  Plus,
  Message,
  Calendar,
  Star,
  ChatLineRound,
} from "@element-plus/icons-vue";
import { userApi, type UserInfo } from "../api/modules/user";
import { postApi, type PostVO } from "../api/modules/post";
import { bookApi, type Book } from "../api/modules/book";
import { followApi } from "../api/modules/follow";
import { likeApi } from "../api/modules/like";

const route = useRoute();
const router = useRouter();

const loading = ref(false);
const profileUser = ref<UserInfo | null>(null);
const isFollowing = ref(false);
const followerCount = ref(0);
const followingCount = ref(0);
const postCount = ref(0);
const activeTab = ref("posts");

// 数据列表
const userPosts = ref<PostVO[]>([]);
const userBooks = ref<Book[]>([]);
const likedPosts = ref<any[]>([]);
const followers = ref<any[]>([]);
const following = ref<any[]>([]);

// 对话框状态
const showEditDialog = ref(false);
const showFollowers = ref(false);
const showFollowing = ref(false);
const saving = ref(false);
const editFormRef = ref<FormInstance>();

// 当前用户信息
const currentUser = JSON.parse(localStorage.getItem("booksphere_user") || "{}");
const currentUserId = currentUser.id;

// 是否自己的主页
const isOwnProfile = computed(() => {
  const profileId = Number(route.params.id);
  return !route.params.id || profileId === currentUserId;
});

// 编辑表单
const editForm = ref({
  nickname: "",
  email: "",
  bio: "",
  avatar: "",
});

// 编辑表单规则
const editRules: FormRules = {
  nickname: [
    { required: true, message: "请输入昵称", trigger: "blur" },
    { min: 2, max: 20, message: "昵称长度在 2 到 20 个字符", trigger: "blur" },
  ],
  email: [
    { required: true, message: "请输入邮箱", trigger: "blur" },
    { type: "email", message: "请输入正确的邮箱地址", trigger: "blur" },
  ],
};

// 加载用户信息
const fetchProfile = async () => {
  loading.value = true;
  try {
    const targetUserId = Number(route.params.id) || currentUserId;

    let response;
    if (isOwnProfile.value) {
      // 获取自己的信息
      response = await userApi.getProfile();
    } else {
      // 获取他人信息
      response = await userApi.getUserById(targetUserId);
    }
    // 从 response.data 中取出实际用户数据
    profileUser.value = response.data as UserInfo;

    // 初始化编辑表单
    if (profileUser.value) {
      editForm.value = {
        nickname: profileUser.value.nickname,
        email: profileUser.value.email,
        bio: profileUser.value.bio || "",
        avatar: profileUser.value.avatar,
      };
    }

    // 获取统计数据
    await fetchStats(targetUserId);

    // 获取用户内容
    await Promise.all([
      fetchUserPosts(targetUserId),
      fetchUserBooks(),
      fetchLikedPosts(targetUserId),
    ]);
  } catch (error) {
    console.error("获取用户信息失败:", error);
    ElMessage.error("获取用户信息失败");
  } finally {
    loading.value = false;
  }
};

// 获取统计数据
const fetchStats = async (userId: number) => {
  try {
    const response = await followApi.getFollowCounts(userId);
    // 从 response.data 中获取数据
    const counts = response.data as { followers: number; following: number };
    followerCount.value = counts.followers;
    followingCount.value = counts.following;
  } catch (error) {
    console.error("获取统计信息失败:", error);
  }
};

// 获取用户书评
const fetchUserPosts = async (userId: number) => {
  try {
    const response = await postApi.getUserPosts(userId, { page: 1, size: 20 });
    // 从 response.data 中获取帖子数组
    const posts = response.data as PostVO[];
    userPosts.value = posts;
    postCount.value = posts.length;
  } catch (error) {
    console.error("获取用户书评失败:", error);
  }
};

// 获取用户书籍
const fetchUserBooks = async () => {
  try {
    const response = await bookApi.getBookList();
    // 从 response.data 中获取书籍数组
    userBooks.value = response.data as Book[];
  } catch (error) {
    console.error("获取用户书籍失败:", error);
  }
};

// 获取点赞列表
const fetchLikedPosts = async (userId: number) => {
  try {
    const response = await likeApi.getUserLikes(userId, { page: 1, size: 20 });
    // 从 response.data 中获取点赞帖子数组
    likedPosts.value = response.data as any[];
  } catch (error) {
    console.error("获取点赞列表失败:", error);
  }
};

// 关注/取消关注
const handleFollow = async () => {
  if (!profileUser.value) return;

  try {
    await followApi.follow(profileUser.value.id);
    isFollowing.value = true;
    followerCount.value++;
    ElMessage.success("关注成功");
  } catch (error) {
    console.error("关注失败:", error);
    ElMessage.error("关注失败");
  }
};

const handleUnfollow = async () => {
  if (!profileUser.value) return;

  try {
    await followApi.unfollow(profileUser.value.id);
    isFollowing.value = false;
    followerCount.value--;
    ElMessage.success("已取消关注");
  } catch (error) {
    console.error("取消关注失败:", error);
    ElMessage.error("取消关注失败");
  }
};

// 保存编辑
const handleSaveProfile = async () => {
  if (!editFormRef.value) return;

  try {
    await editFormRef.value.validate();
    saving.value = true;

    await userApi.updateProfile({
      nickname: editForm.value.nickname,
      email: editForm.value.email,
      bio: editForm.value.bio,
    });

    ElMessage.success("保存成功");
    showEditDialog.value = false;

    // 刷新用户信息
    if (profileUser.value) {
      profileUser.value.nickname = editForm.value.nickname;
      profileUser.value.email = editForm.value.email;
      profileUser.value.bio = editForm.value.bio;
    }
  } catch (error) {
    console.error("保存失败:", error);
    ElMessage.error("保存失败");
  } finally {
    saving.value = false;
  }
};

// 头像变更
const handleAvatarChange = async (file: any) => {
  const formData = new FormData();
  formData.append("file", file.raw);

  try {
    const response = await userApi.uploadAvatar(formData);
    // 假设后端返回的 data 是头像 URL 字符串
    const avatarUrl = response.data as string;
    editForm.value.avatar = avatarUrl;
    if (profileUser.value) {
      profileUser.value.avatar = avatarUrl;
    }
    ElMessage.success("头像更新成功");
  } catch (error) {
    console.error("头像上传失败:", error);
    ElMessage.error("头像上传失败");
  }
};

// 导航
const goToProfile = (userId: number) => {
  router.push(`/profile/${userId}`);
};

const goToPostDetail = (postId: number) => {
  router.push(`/post/${postId}`);
};

const goToBookDetail = (bookId: number) => {
  router.push(`/book/${bookId}`);
};

const goBack = () => {
  router.back();
};

// 工具函数
const formatDate = (dateString: string) => {
  if (!dateString) return "";
  const date = new Date(dateString);
  return date.toLocaleDateString();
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
  fetchProfile();
});
</script>

<style scoped>
/* 样式部分保持不变，与原来相同，为节省篇幅此处省略 */
.profile-container {
  max-width: 1000px;
  margin: 0 auto;
  padding: 20px;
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

.profile-header {
  background: white;
  border-radius: 12px;
  overflow: hidden;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.1);
  margin-bottom: 24px;
}

.profile-cover {
  height: 200px;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  position: relative;
}

.profile-avatar-section {
  position: absolute;
  bottom: -50px;
  left: 40px;
  border: 4px solid white;
  border-radius: 50%;
}

.profile-info-section {
  padding: 60px 40px 30px;
}

.profile-main-info {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-bottom: 20px;
  flex-wrap: wrap;
}

.profile-name {
  font-size: 28px;
  font-weight: 700;
  color: #303133;
  margin: 0;
}

.profile-username {
  color: #909399;
  font-size: 16px;
}

.profile-edit-btn,
.profile-follow-btn {
  margin-left: auto;
}

.profile-stats {
  display: flex;
  gap: 40px;
  margin-bottom: 20px;
}

.stat-item {
  cursor: pointer;
  text-align: center;
  transition: color 0.3s;
}

.stat-item:hover {
  color: #409eff;
}

.stat-value {
  display: block;
  font-size: 24px;
  font-weight: 700;
  color: #303133;
}

.stat-label {
  font-size: 14px;
  color: #909399;
}

.profile-bio {
  color: #606266;
  line-height: 1.6;
  margin-bottom: 16px;
}

.profile-email,
.profile-join-date {
  display: flex;
  align-items: center;
  gap: 8px;
  color: #909399;
  font-size: 14px;
  margin-bottom: 8px;
}

.profile-tabs {
  background: white;
  border-radius: 12px;
  padding: 20px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.1);
}

.empty-tab {
  text-align: center;
  padding: 60px;
  color: #909399;
}

.posts-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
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
  margin-bottom: 12px;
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
  align-items: center;
  color: #909399;
  font-size: 14px;
}

.post-footer span {
  display: flex;
  align-items: center;
  gap: 4px;
}

.post-time {
  margin-left: auto;
}

.books-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(200px, 1fr));
  gap: 20px;
}

.book-item {
  cursor: pointer;
  transition: transform 0.3s;
}

.book-item:hover {
  transform: translateY(-3px);
}

.book-cover {
  width: 100%;
  height: 200px;
  background: #f5f7fa;
  border-radius: 8px;
  overflow: hidden;
  margin-bottom: 12px;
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
  font-size: 48px;
  font-weight: 600;
}

.book-title {
  font-size: 16px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 4px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.book-author {
  font-size: 14px;
  color: #909399;
}

.avatar-tip {
  font-size: 12px;
  color: #909399;
  margin-top: 8px;
  text-align: center;
}

.user-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.user-list-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px;
  border-radius: 8px;
  transition: background-color 0.3s;
}

.user-list-item:hover {
  background-color: #f5f7fa;
}

.user-list-info {
  flex: 1;
  display: flex;
  flex-direction: column;
}

.user-list-name {
  font-weight: 500;
  color: #303133;
}

.user-list-bio {
  font-size: 12px;
  color: #909399;
}

.empty-dialog {
  text-align: center;
  padding: 40px;
  color: #909399;
}

@media (max-width: 768px) {
  .profile-avatar-section {
    left: 50%;
    transform: translateX(-50%);
  }

  .profile-info-section {
    padding-top: 70px;
    text-align: center;
  }

  .profile-main-info {
    justify-content: center;
  }

  .profile-stats {
    justify-content: center;
  }

  .posts-grid,
  .books-grid {
    grid-template-columns: 1fr;
  }
}
</style>
