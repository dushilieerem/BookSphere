<template>
  <div class="settings-container">
    <!-- 页面头部 -->
    <div class="page-header">
      <h1 class="page-title">⚙️ 设置</h1>
      <p class="page-subtitle">管理您的账户和应用设置</p>
    </div>

    <div class="settings-layout">
      <!-- 设置导航 -->
      <div class="settings-nav">
        <el-menu
          :default-active="activeSetting"
          class="settings-menu"
          @select="handleMenuSelect"
        >
          <el-menu-item index="profile">
            <el-icon><User /></el-icon>
            <span>个人资料</span>
          </el-menu-item>
          <el-menu-item index="security">
            <el-icon><Lock /></el-icon>
            <span>安全设置</span>
          </el-menu-item>
          <el-menu-item index="notification">
            <el-icon><Bell /></el-icon>
            <span>通知设置</span>
          </el-menu-item>
          <el-menu-item index="privacy">
            <el-icon><Hide /></el-icon>
            <span>隐私设置</span>
          </el-menu-item>
          <el-menu-item index="about">
            <el-icon><InfoFilled /></el-icon>
            <span>关于</span>
          </el-menu-item>
        </el-menu>
      </div>

      <!-- 设置内容 -->
      <div class="settings-content">
        <!-- 个人资料设置 -->
        <div v-if="activeSetting === 'profile'" class="setting-section">
          <h2 class="section-title">个人资料</h2>

          <el-form
            ref="profileFormRef"
            :model="profileForm"
            :rules="profileRules"
            label-width="80px"
            class="setting-form"
          >
            <el-form-item label="头像">
              <div class="avatar-section">
                <el-avatar :size="80" :src="profileForm.avatar">
                  {{ profileForm.nickname?.charAt(0) }}
                </el-avatar>
                <div class="avatar-actions">
                  <el-upload
                    :show-file-list="false"
                    :auto-upload="false"
                    :on-change="handleAvatarChange"
                  >
                    <el-button size="small">更换头像</el-button>
                  </el-upload>
                  <p class="avatar-tip">支持 JPG、PNG 格式，建议 200x200px</p>
                </div>
              </div>
            </el-form-item>

            <el-form-item label="昵称" prop="nickname">
              <el-input v-model="profileForm.nickname" placeholder="请输入昵称" />
            </el-form-item>

            <el-form-item label="邮箱" prop="email">
              <el-input v-model="profileForm.email" placeholder="请输入邮箱" />
            </el-form-item>

            <el-form-item label="简介" prop="bio">
              <el-input
                v-model="profileForm.bio"
                type="textarea"
                :rows="4"
                placeholder="介绍一下自己..."
                maxlength="200"
                show-word-limit
              />
            </el-form-item>

            <el-form-item>
              <el-button
                type="primary"
                :loading="savingProfile"
                @click="handleSaveProfile"
              >
                保存修改
              </el-button>
            </el-form-item>
          </el-form>
        </div>

        <!-- 安全设置 -->
        <div v-if="activeSetting === 'security'" class="setting-section">
          <h2 class="section-title">安全设置</h2>

          <el-card class="setting-card">
            <template #header>
              <span>修改密码</span>
            </template>

            <el-form
              ref="passwordFormRef"
              :model="passwordForm"
              :rules="passwordRules"
              label-width="100px"
              class="setting-form"
            >
              <el-form-item label="当前密码" prop="oldPassword">
                <el-input
                  v-model="passwordForm.oldPassword"
                  type="password"
                  placeholder="请输入当前密码"
                  show-password
                />
              </el-form-item>

              <el-form-item label="新密码" prop="newPassword">
                <el-input
                  v-model="passwordForm.newPassword"
                  type="password"
                  placeholder="请输入新密码"
                  show-password
                />
              </el-form-item>

              <el-form-item label="确认密码" prop="confirmPassword">
                <el-input
                  v-model="passwordForm.confirmPassword"
                  type="password"
                  placeholder="请确认新密码"
                  show-password
                />
              </el-form-item>

              <el-form-item>
                <el-button
                  type="primary"
                  :loading="savingPassword"
                  @click="handleChangePassword"
                >
                  修改密码
                </el-button>
              </el-form-item>
            </el-form>
          </el-card>

          <el-card class="setting-card">
            <template #header>
              <span>登录设备</span>
            </template>

            <div class="device-list">
              <div class="device-item">
                <div class="device-info">
                  <el-icon><Monitor /></el-icon>
                  <div>
                    <p class="device-name">当前设备</p>
                    <p class="device-time">最近活跃：刚刚</p>
                  </div>
                </div>
                <el-tag type="success" size="small">当前</el-tag>
              </div>
            </div>
          </el-card>
        </div>

        <!-- 通知设置 -->
        <div v-if="activeSetting === 'notification'" class="setting-section">
          <h2 class="section-title">通知设置</h2>

          <el-card class="setting-card">
            <template #header>
              <span>通知偏好</span>
            </template>

            <div class="notification-options">
              <div class="notification-item">
                <div class="notification-info">
                  <h4>点赞通知</h4>
                  <p>当有人点赞你的书评时发送通知</p>
                </div>
                <el-switch v-model="notificationSettings.like" />
              </div>

              <div class="notification-item">
                <div class="notification-info">
                  <h4>评论通知</h4>
                  <p>当有人评论你的书评时发送通知</p>
                </div>
                <el-switch v-model="notificationSettings.comment" />
              </div>

              <div class="notification-item">
                <div class="notification-info">
                  <h4>关注通知</h4>
                  <p>当有人关注你时发送通知</p>
                </div>
                <el-switch v-model="notificationSettings.follow" />
              </div>

              <div class="notification-item">
                <div class="notification-info">
                  <h4>系统通知</h4>
                  <p>接收系统公告和活动通知</p>
                </div>
                <el-switch v-model="notificationSettings.system" />
              </div>
            </div>

            <el-button
              type="primary"
              :loading="savingNotification"
              @click="handleSaveNotification"
              class="save-btn"
            >
              保存设置
            </el-button>
          </el-card>
        </div>

        <!-- 隐私设置 -->
        <div v-if="activeSetting === 'privacy'" class="setting-section">
          <h2 class="section-title">隐私设置</h2>

          <el-card class="setting-card">
            <template #header>
              <span>隐私选项</span>
            </template>

            <div class="privacy-options">
              <div class="privacy-item">
                <div class="privacy-info">
                  <h4>个人资料公开</h4>
                  <p>允许其他用户查看你的个人资料</p>
                </div>
                <el-switch v-model="privacySettings.profilePublic" />
              </div>

              <div class="privacy-item">
                <div class="privacy-info">
                  <h4>书架公开</h4>
                  <p>允许其他用户查看你的书架</p>
                </div>
                <el-switch v-model="privacySettings.bookshelfPublic" />
              </div>

              <div class="privacy-item">
                <div class="privacy-info">
                  <h4>阅读记录公开</h4>
                  <p>允许其他用户查看你的阅读记录</p>
                </div>
                <el-switch v-model="privacySettings.readingHistoryPublic" />
              </div>
            </div>

            <el-button
              type="primary"
              :loading="savingPrivacy"
              @click="handleSavePrivacy"
              class="save-btn"
            >
              保存设置
            </el-button>
          </el-card>
        </div>

        <!-- 关于 -->
        <div v-if="activeSetting === 'about'" class="setting-section">
          <h2 class="section-title">关于</h2>

          <el-card class="about-card">
            <div class="about-header">
              <h3>📚 BookSphere</h3>
              <p class="about-version">版本 1.0.0</p>
            </div>

            <div class="about-info">
              <div class="about-item">
                <span class="about-label">技术栈</span>
                <span class="about-value">Vue 3 + TypeScript + Element Plus</span>
              </div>
              <div class="about-item">
                <span class="about-label">后端服务</span>
                <span class="about-value">Java + Spring Boot</span>
              </div>
              <div class="about-item">
                <span class="about-label">AI 引擎</span>
                <span class="about-value">BookMate Agent + Reading Partner</span>
              </div>
              <div class="about-item">
                <span class="about-label">存储服务</span>
                <span class="about-value">MinIO + Elasticsearch</span>
              </div>
              <div class="about-item">
                <span class="about-label">消息队列</span>
                <span class="about-value">RocketMQ</span>
              </div>
            </div>

            <div class="about-links">
              <el-button text @click="openGithub">GitHub</el-button>
              <el-button text @click="openDocs">文档</el-button>
              <el-button text @click="openFeedback">反馈</el-button>
            </div>
          </el-card>

          <!-- 退出登录 -->
          <el-card class="logout-card">
            <div class="logout-section">
              <div class="logout-info">
                <h4>退出登录</h4>
                <p>退出当前账号，下次需要重新登录</p>
              </div>
              <el-button type="danger" @click="handleLogout">退出登录</el-button>
            </div>
          </el-card>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import {
  User, Lock, Bell, Hide, InfoFilled,
  Monitor
} from '@element-plus/icons-vue'
import { userApi } from '../api/modules/user'

const router = useRouter()

const activeSetting = ref('profile')

// 表单引用
const profileFormRef = ref<FormInstance>()
const passwordFormRef = ref<FormInstance>()

// 保存状态
const savingProfile = ref(false)
const savingPassword = ref(false)
const savingNotification = ref(false)
const savingPrivacy = ref(false)

// 个人资料表单
const profileForm = reactive({
  nickname: '',
  email: '',
  bio: '',
  avatar: ''
})

// 个人资料规则
const profileRules: FormRules = {
  nickname: [
    { required: true, message: '请输入昵称', trigger: 'blur' },
    { min: 2, max: 20, message: '昵称长度在 2 到 20 个字符', trigger: 'blur' }
  ],
  email: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    { type: 'email', message: '请输入正确的邮箱地址', trigger: 'blur' }
  ]
}

// 密码表单
const passwordForm = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: ''
})

// 密码规则
const validateConfirmPassword = (rule: any, value: string, callback: any) => {
  if (value === '') {
    callback(new Error('请确认密码'))
  } else if (value !== passwordForm.newPassword) {
    callback(new Error('两次输入密码不一致'))
  } else {
    callback()
  }
}

const passwordRules: FormRules = {
  oldPassword: [
    { required: true, message: '请输入当前密码', trigger: 'blur' }
  ],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度在 6 到 20 个字符', trigger: 'blur' },
    { pattern: /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)/, message: '密码必须包含大小写字母和数字', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, validator: validateConfirmPassword, trigger: 'blur' }
  ]
}

// 通知设置
const notificationSettings = reactive({
  like: true,
  comment: true,
  follow: true,
  system: true
})

// 隐私设置
const privacySettings = reactive({
  profilePublic: true,
  bookshelfPublic: true,
  readingHistoryPublic: false
})

// 加载用户信息
const loadUserInfo = async () => {
  try {
    const userInfo = JSON.parse(localStorage.getItem('booksphere_user') || '{}')
    profileForm.nickname = userInfo.nickname || ''
    profileForm.email = userInfo.email || ''
    profileForm.bio = userInfo.bio || ''
    profileForm.avatar = userInfo.avatar || ''
  } catch (error) {
    console.error('加载用户信息失败:', error)
  }
}

// 菜单选择
const handleMenuSelect = (index: string) => {
  activeSetting.value = index
}

// 保存个人资料
const handleSaveProfile = async () => {
  if (!profileFormRef.value) return

  try {
    await profileFormRef.value.validate()
    savingProfile.value = true

    await userApi.updateProfile({
      nickname: profileForm.nickname,
      email: profileForm.email,
      bio: profileForm.bio
    })

    ElMessage.success('个人资料更新成功')
  } catch (error) {
    console.error('保存失败:', error)
    ElMessage.error('保存失败')
  } finally {
    savingProfile.value = false
  }
}

// 头像变更
const handleAvatarChange = (file: any) => {
  const formData = new FormData()
  formData.append('file', file.raw)

  userApi.uploadAvatar(formData).then((response: any) => {
    const avatarUrl = response
    profileForm.avatar = avatarUrl
    ElMessage.success('头像更新成功')
  }).catch((error: any) => {
    console.error('头像上传失败:', error)
    ElMessage.error('头像上传失败')
  })
}

// 修改密码
const handleChangePassword = async () => {
  if (!passwordFormRef.value) return

  try {
    await passwordFormRef.value.validate()
    savingPassword.value = true

    await userApi.changePassword(
      passwordForm.oldPassword,
      passwordForm.newPassword
    )

    ElMessage.success('密码修改成功')
    passwordForm.oldPassword = ''
    passwordForm.newPassword = ''
    passwordForm.confirmPassword = ''
  } catch (error: any) {
    console.error('密码修改失败:', error)
    ElMessage.error(error.message || '密码修改失败')
  } finally {
    savingPassword.value = false
  }
}

// 保存通知设置
const handleSaveNotification = () => {
  savingNotification.value = true
  // 模拟保存
  setTimeout(() => {
    localStorage.setItem('notification_settings', JSON.stringify(notificationSettings))
    ElMessage.success('通知设置保存成功')
    savingNotification.value = false
  }, 500)
}

// 保存隐私设置
const handleSavePrivacy = () => {
  savingPrivacy.value = true
  // 模拟保存
  setTimeout(() => {
    localStorage.setItem('privacy_settings', JSON.stringify(privacySettings))
    ElMessage.success('隐私设置保存成功')
    savingPrivacy.value = false
  }, 500)
}

// 关于链接
const openGithub = () => {
  window.open('https://github.com', '_blank')
}

const openDocs = () => {
  window.open('https://github.com', '_blank')
}

const openFeedback = () => {
  ElMessage.info('反馈功能开发中...')
}

// 退出登录
const handleLogout = async () => {
  try {
    await ElMessageBox.confirm('确定要退出登录吗？', '退出登录', {
      confirmButtonText: '确定退出',
      cancelButtonText: '取消',
      type: 'warning'
    })

    localStorage.removeItem('booksphere_token')
    localStorage.removeItem('booksphere_user')
    ElMessage.success('已退出登录')
    router.push('/login')
  } catch (error) {
    // 用户取消
  }
}

// 生命周期
onMounted(() => {
  loadUserInfo()
})
</script>

<style scoped>
.settings-container {
  max-width: 1000px;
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

.settings-layout {
  display: grid;
  grid-template-columns: 200px 1fr;
  gap: 24px;
}

.settings-nav {
  background: white;
  border-radius: 12px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.1);
  overflow: hidden;
}

.settings-menu {
  border-right: none;
}

.settings-content {
  display: flex;
  flex-direction: column;
  gap: 24px;
}

.section-title {
  font-size: 24px;
  color: #303133;
  margin-bottom: 24px;
}

.setting-form {
  max-width: 600px;
}

.setting-card {
  margin-bottom: 24px;
}

.avatar-section {
  display: flex;
  align-items: center;
  gap: 20px;
}

.avatar-actions {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.avatar-tip {
  font-size: 12px;
  color: #909399;
  margin: 0;
}

.device-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.device-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 12px;
  background: #f5f7fa;
  border-radius: 8px;
}

.device-info {
  display: flex;
  align-items: center;
  gap: 12px;
}

.device-info .el-icon {
  font-size: 24px;
  color: #909399;
}

.device-name {
  font-weight: 500;
  color: #303133;
  margin-bottom: 4px;
}

.device-time {
  font-size: 12px;
  color: #909399;
  margin: 0;
}

.notification-options,
.privacy-options {
  display: flex;
  flex-direction: column;
  gap: 20px;
  margin-bottom: 20px;
}

.notification-item,
.privacy-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 16px;
  background: #f5f7fa;
  border-radius: 8px;
}

.notification-info h4,
.privacy-info h4 {
  font-size: 16px;
  color: #303133;
  margin-bottom: 4px;
}

.notification-info p,
.privacy-info p {
  font-size: 14px;
  color: #909399;
  margin: 0;
}

.save-btn {
  margin-top: 20px;
}

.about-card {
  text-align: center;
  margin-bottom: 24px;
}

.about-header {
  margin-bottom: 30px;
}

.about-header h3 {
  font-size: 28px;
  color: #303133;
  margin-bottom: 8px;
}

.about-version {
  color: #909399;
  font-size: 16px;
}

.about-info {
  display: flex;
  flex-direction: column;
  gap: 16px;
  margin-bottom: 30px;
  padding: 20px;
  background: #f5f7fa;
  border-radius: 8px;
  text-align: left;
}

.about-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.about-label {
  color: #909399;
  font-size: 14px;
}

.about-value {
  color: #303133;
  font-weight: 500;
}

.about-links {
  display: flex;
  justify-content: center;
  gap: 20px;
}

.logout-card {
  border-color: #f56c6c;
}

.logout-section {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.logout-info h4 {
  font-size: 16px;
  color: #303133;
  margin-bottom: 4px;
}

.logout-info p {
  font-size: 14px;
  color: #909399;
  margin: 0;
}

@media (max-width: 768px) {
  .settings-layout {
    grid-template-columns: 1fr;
  }

  .settings-nav {
    margin-bottom: 20px;
  }

  .settings-menu {
    display: flex;
    overflow-x: auto;
  }

  .settings-menu .el-menu-item {
    white-space: nowrap;
  }

  .about-item {
    flex-direction: column;
    align-items: flex-start;
    gap: 4px;
  }

  .logout-section {
    flex-direction: column;
    gap: 16px;
    text-align: center;
  }
}
</style>