<template>
  <div class="login-container">
    <div class="login-card">
      <div class="login-header">
        <h1 class="login-title">📚 BookSphere</h1>
        <p class="login-subtitle">智能阅读社交平台</p>
      </div>
      
      <el-form 
        ref="loginFormRef" 
        :model="loginForm" 
        :rules="loginRules" 
        class="login-form"
        @submit.prevent="handleLogin"
      >
        <el-form-item prop="username">
          <el-input
            v-model="loginForm.username"
            placeholder="请输入用户名"
            size="large"
            prefix-icon="User"
          />
        </el-form-item>
        
        <el-form-item prop="password">
          <el-input
            v-model="loginForm.password"
            type="password"
            placeholder="请输入密码"
            size="large"
            prefix-icon="Lock"
            show-password
          />
        </el-form-item>
        
        <el-form-item>
          <el-button
            type="primary"
            size="large"
            class="login-btn"
            :loading="loading"
            @click="handleLogin"
          >
            登录
          </el-button>
        </el-form-item>
        
        <div class="login-footer">
          <span class="register-link">
            还没有账号？
            <router-link to="/register">立即注册</router-link>
          </span>
        </div>
      </el-form>
    </div>
    
    <div class="login-features">
      <h2>BookSphere 特色功能</h2>
      <div class="features-grid">
        <div class="feature-item">
          <div class="feature-icon">🤖</div>
          <h3>AI 智能阅读助手</h3>
          <p>基于大模型的智能问答与内容解析</p>
        </div>
        <div class="feature-item">
          <div class="feature-icon">📖</div>
          <h3>电子书管理</h3>
          <p>支持 PDF 格式，智能解析与分类</p>
        </div>
        <div class="feature-item">
          <div class="feature-icon">👥</div>
          <h3>阅读社交社区</h3>
          <p>书评分享、点赞关注、Feed 流</p>
        </div>
        <div class="feature-item">
          <div class="feature-icon">⚡</div>
          <h3>限时秒杀</h3>
          <p>高并发秒杀系统，抢购热门电子书</p>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { userApi } from '../api/modules/user'

const router = useRouter()
const loginFormRef = ref<FormInstance>()
const loading = ref(false)

// 登录表单
const loginForm = reactive({
  username: '',
  password: ''
})

// 表单验证规则
const loginRules: FormRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 3, max: 20, message: '用户名长度在 3 到 20 个字符', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度在 6 到 20 个字符', trigger: 'blur' }
  ]
}

// 处理登录
const handleLogin = async () => {
  if (!loginFormRef.value) return
  
  try {
    await loginFormRef.value.validate()
    loading.value = true
    
    const response = await userApi.login({
      username: loginForm.username,
      password: loginForm.password
    })
    
    // 修复：从 AxiosResponse 中提取实际数据
    // 如果 API 层已返回 data，则直接使用 response；否则取 response.data
    const result = (response as any).data ? (response as any).data : response
    
    // 保存 token 和用户信息
    localStorage.setItem('booksphere_token', result.token)
    localStorage.setItem('booksphere_user', JSON.stringify(result.userInfo))
    
    ElMessage.success('登录成功！')
    router.push('/home')
  } catch (error: any) {
    console.error('登录失败:', error)
    ElMessage.error(error.message || '登录失败，请检查用户名和密码')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-container {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  padding: 20px;
}

.login-card {
  width: 400px;
  background: white;
  border-radius: 12px;
  padding: 40px;
  box-shadow: 0 20px 60px rgba(0, 0, 0, 0.3);
  margin-right: 50px;
}

.login-header {
  text-align: center;
  margin-bottom: 40px;
}

.login-title {
  font-size: 32px;
  font-weight: 800;
  color: #2c3e50;
  margin-bottom: 8px;
}

.login-subtitle {
  font-size: 16px;
  color: #7f8c8d;
  margin: 0;
}

.login-form {
  margin-top: 30px;
}

.login-btn {
  width: 100%;
  height: 48px;
  font-size: 16px;
  margin-top: 10px;
}

.login-footer {
  text-align: center;
  margin-top: 20px;
  padding-top: 20px;
  border-top: 1px solid #eee;
}

.register-link {
  color: #7f8c8d;
  font-size: 14px;
}

.register-link a {
  color: #409eff;
  text-decoration: none;
  font-weight: 500;
}

.register-link a:hover {
  text-decoration: underline;
}

.login-features {
  max-width: 600px;
  background: rgba(255, 255, 255, 0.9);
  border-radius: 12px;
  padding: 40px;
  box-shadow: 0 20px 60px rgba(0, 0, 0, 0.2);
}

.login-features h2 {
  text-align: center;
  color: #2c3e50;
  margin-bottom: 40px;
  font-size: 28px;
}

.features-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 30px;
}

.feature-item {
  text-align: center;
  padding: 20px;
  background: white;
  border-radius: 8px;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.1);
  transition: transform 0.3s ease;
}

.feature-item:hover {
  transform: translateY(-5px);
}

.feature-icon {
  font-size: 40px;
  margin-bottom: 15px;
}

.feature-item h3 {
  color: #2c3e50;
  margin-bottom: 10px;
  font-size: 18px;
}

.feature-item p {
  color: #7f8c8d;
  font-size: 14px;
  line-height: 1.5;
  margin: 0;
}

@media (max-width: 1024px) {
  .login-container {
    flex-direction: column;
    padding: 40px 20px;
  }
  
  .login-card {
    margin-right: 0;
    margin-bottom: 40px;
    width: 100%;
    max-width: 400px;
  }
  
  .login-features {
    width: 100%;
    max-width: 400px;
  }
  
  .features-grid {
    grid-template-columns: 1fr;
  }
}
</style>