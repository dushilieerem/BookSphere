<template>
  <div class="async-upload-container">
    <el-card class="upload-card">
      <template #header>
        <div class="card-header">
          <span class="card-title">🚀 异步上传书籍（企业级架构）</span>
          <el-tag type="success">RocketMQ + WebSocket</el-tag>
        </div>
      </template>
      
      <div class="upload-steps">
        <div class="step" :class="{ active: currentStep === 1, completed: currentStep > 1 }">
          <div class="step-number">1</div>
          <div class="step-content">
            <h4>选择文件</h4>
            <p>选择要上传的PDF文件</p>
            
            <div v-if="currentStep === 1" class="step-action">
              <el-upload
                class="upload-demo"
                drag
                :auto-upload="false"
                :on-change="handleFileChange"
                :before-upload="beforeUpload"
                :show-file-list="false"
                accept=".pdf,.PDF"
              >
                <el-icon class="el-icon--upload"><upload-filled /></el-icon>
                <div class="el-upload__text">
                  拖拽文件到此处或 <em>点击选择</em>
                </div>
                <template #tip>
                  <div class="el-upload__tip">
                    仅支持PDF文件，单个文件不超过100MB
                  </div>
                </template>
              </el-upload>
              
              <div v-if="selectedFile" class="file-info">
                <el-icon><document /></el-icon>
                <span>{{ selectedFile.name }} ({{ formatFileSize(selectedFile.size) }})</span>
                <el-button type="text" @click="selectedFile = null">重新选择</el-button>
              </div>
              
              <div class="step-buttons">
                <el-button 
                  type="primary" 
                  :disabled="!selectedFile"
                  @click="goToStep(2)"
                >
                  下一步
                </el-button>
              </div>
            </div>
          </div>
        </div>
        
        <div class="step" :class="{ active: currentStep === 2, completed: currentStep > 2 }">
          <div class="step-number">2</div>
          <div class="step-content">
            <h4>填写书籍信息</h4>
            <p>输入书籍的基本信息</p>
            
            <div v-if="currentStep === 2" class="step-action">
              <el-form 
                ref="bookFormRef" 
                :model="bookForm" 
                :rules="bookRules" 
                label-width="100px"
                class="book-form"
              >
                <el-form-item label="书名" prop="title">
                  <el-input 
                    v-model="bookForm.title" 
                    placeholder="请输入书籍名称"
                    clearable
                  />
                </el-form-item>
                
                <el-form-item label="作者" prop="author">
                  <el-input 
                    v-model="bookForm.author" 
                    placeholder="请输入作者"
                    clearable
                  />
                </el-form-item>
                
                <el-form-item label="分类" prop="category">
                  <el-select 
                    v-model="bookForm.category" 
                    placeholder="请选择分类"
                    clearable
                    style="width: 100%"
                  >
                    <el-option label="文学小说" value="文学小说" />
                    <el-option label="科学技术" value="科学技术" />
                    <el-option label="经济管理" value="经济管理" />
                    <el-option label="人文社科" value="人文社科" />
                    <el-option label="教育学习" value="教育学习" />
                    <el-option label="其他" value="其他" />
                  </el-select>
                </el-form-item>
                
                <el-form-item label="封面图" prop="cover">
                  <el-input 
                    v-model="bookForm.cover" 
                    placeholder="封面图URL（可选）"
                    clearable
                  />
                </el-form-item>
              </el-form>
              
              <div class="step-buttons">
                <el-button @click="goToStep(1)">上一步</el-button>
                <el-button 
                  type="primary" 
                  :loading="uploading"
                  @click="startAsyncUpload"
                >
                  {{ uploading ? '上传中...' : '开始上传' }}
                </el-button>
              </div>
            </div>
          </div>
        </div>
        
        <div class="step" :class="{ active: currentStep === 3 }">
          <div class="step-number">3</div>
          <div class="step-content">
            <h4>上传与解析进度</h4>
            <p>实时查看上传和AI解析进度</p>
            
            <div v-if="currentStep === 3" class="step-action">
              <div class="progress-section" v-if="!uploadComplete">
                <div class="progress-header">
                  <el-icon><upload /></el-icon>
                  <span>文件上传进度</span>
                </div>
                <el-progress 
                  :percentage="uploadProgress" 
                  :status="uploadStatus"
                  :stroke-width="10"
                  class="upload-progress"
                />
                <div class="progress-message">{{ uploadMessage }}</div>
              </div>
              
              <div class="progress-section">
                <div class="progress-header">
                  <el-icon><cpu /></el-icon>
                  <span>AI解析进度</span>
                  <el-tag size="small" type="info">RocketMQ异步处理</el-tag>
                </div>
                <el-progress 
                  :percentage="parseProgress" 
                  :status="parseStatus"
                  :stroke-width="10"
                  class="parse-progress"
                />
                <div class="progress-message">{{ parseMessage }}</div>
                
                <div class="progress-details" v-if="parseProgress > 0">
                  <div class="detail-item">
                    <span class="detail-label">当前状态：</span>
                    <span class="detail-value">{{ parseStatusText }}</span>
                  </div>
                  <div class="detail-item">
                    <span class="detail-label">开始时间：</span>
                    <span class="detail-value">{{ formatTime(startTime) }}</span>
                  </div>
                  <div class="detail-item">
                    <span class="detail-label">已用时间：</span>
                    <span class="detail-value">{{ elapsedTime }}</span>
                  </div>
                  <div class="detail-item" v-if="bookId">
                    <span class="detail-label">书籍ID：</span>
                    <span class="detail-value">{{ bookId }}</span>
                    <el-button 
                      type="text" 
                      size="small"
                      @click="copyBookId"
                    >
                      复制
                    </el-button>
                  </div>
                </div>
              </div>
              
              <div class="websocket-status">
                <el-tag 
                  :type="websocketConnected ? 'success' : 'danger'"
                  size="small"
                >
                  <el-icon><connection /></el-icon>
                  {{ websocketConnected ? '实时推送已连接' : '实时推送未连接' }}
                </el-tag>
                <span class="status-text">
                  {{ websocketConnected ? '进度将实时推送' : '请刷新页面重试' }}
                </span>
              </div>
              
              <div class="step-buttons">
                <el-button 
                  type="primary" 
                  @click="goToBookShelf"
                  v-if="parseComplete"
                >
                  查看书架
                </el-button>
                <el-button 
                  @click="uploadAnother"
                >
                  上传另一本书
                </el-button>
              </div>
            </div>
          </div>
        </div>
      </div>
    </el-card>
    
    <BookProgressWebSocket
      v-if="userId"
      :userId="userId"
      @progress-update="handleProgressUpdate"
      @parse-complete="handleParseComplete"
      @parse-error="handleParseError"
      @open-book="openBookDetails"
      @open-chat="openChat"
      ref="progressWebSocketRef"
    />
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted, computed } from 'vue'
// 🟢 修复1: 增加 type 关键字，并移除未使用的 ElMessageBox
import { ElMessage, type FormInstance } from 'element-plus'
import {
  UploadFilled,
  Document,
  Upload,
  Cpu,
  Connection
} from '@element-plus/icons-vue'
import axios from 'axios'
import BookProgressWebSocket from './BookProgressWebSocket.vue'

// Props
const props = defineProps<{
  userId: number
}>()

// Emits
const emit = defineEmits<{
  success: []
}>()

// Refs
const bookFormRef = ref<FormInstance>()
const progressWebSocketRef = ref<InstanceType<typeof BookProgressWebSocket>>()

// State
const currentStep = ref(1)
const selectedFile = ref<File | null>(null)
const uploading = ref(false)
const uploadComplete = ref(false)
const uploadProgress = ref(0)
const uploadStatus = ref<'success' | 'exception' | 'warning'>('success')
const uploadMessage = ref('等待上传...')
const parseProgress = ref(0)
const parseStatus = ref<'success' | 'exception' | 'warning'>('warning')
const parseMessage = ref('等待文件上传完成...')
const parseStatusText = ref('等待中')
const parseComplete = ref(false)
const startTime = ref<number>(0)
// 注意这里定义了外层的响应式 bookId
const bookId = ref<number | null>(null)
const websocketConnected = ref(false)

// 表单数据
const bookForm = reactive({
  title: '',
  author: '',
  category: '',
  cover: ''
})

// 表单验证规则
const bookRules = {
  title: [
    { required: true, message: '请输入书名', trigger: 'blur' },
    { min: 1, max: 100, message: '长度在 1 到 100 个字符', trigger: 'blur' }
  ],
  author: [
    { required: true, message: '请输入作者', trigger: 'blur' },
    { min: 1, max: 50, message: '长度在 1 到 50 个字符', trigger: 'blur' }
  ],
  category: [
    { required: true, message: '请选择分类', trigger: 'change' }
  ]
}

// 计算属性
const elapsedTime = computed(() => {
  if (!startTime.value) return '0秒'
  const seconds = Math.floor((Date.now() - startTime.value) / 1000)
  if (seconds < 60) return `${seconds}秒`
  const minutes = Math.floor(seconds / 60)
  const remainingSeconds = seconds % 60
  return `${minutes}分${remainingSeconds}秒`
})

// 方法
const goToStep = (step: number) => {
  currentStep.value = step
}

const handleFileChange = (file: any) => {
  selectedFile.value = file.raw
}

const beforeUpload = (file: File) => {
  // 检查文件类型
  const isPDF = file.type === 'application/pdf' || file.name.endsWith('.pdf')
  if (!isPDF) {
    ElMessage.error('只能上传PDF文件')
    return false
  }
  
  // 检查文件大小（100MB）
  const isLt100M = file.size / 1024 / 1024 < 100
  if (!isLt100M) {
    ElMessage.error('文件大小不能超过100MB')
    return false
  }
  
  return true
}

const formatFileSize = (bytes: number) => {
  if (bytes === 0) return '0 Bytes'
  const k = 1024
  const sizes = ['Bytes', 'KB', 'MB', 'GB']
  const i = Math.floor(Math.log(bytes) / Math.log(k))
  return parseFloat((bytes / Math.pow(k, i)).toFixed(2)) + ' ' + sizes[i]
}

const formatTime = (timestamp: number) => {
  if (!timestamp) return '--'
  const date = new Date(timestamp)
  return date.toLocaleTimeString()
}

const startAsyncUpload = async () => {
  if (!selectedFile.value) {
    ElMessage.error('请先选择文件')
    return
  }
  
  // 验证表单
  try {
    await bookFormRef.value?.validate()
  } catch (error) {
    ElMessage.error('请填写完整的书籍信息')
    return
  }
  
  uploading.value = true
  startTime.value = Date.now()
  
  try {
    // 步骤1: 获取预签名URL
    uploadMessage.value = '获取上传链接...'
    uploadProgress.value = 10
    
    const uploadUrlResponse = await axios.get('/api/book/async/upload-url', {
      params: {
        fileName: selectedFile.value.name
      }
    })
    
    if (uploadUrlResponse.data.code !== 200) {
      throw new Error(uploadUrlResponse.data.message || '获取上传链接失败')
    }
    
    const presignedUrl = uploadUrlResponse.data.data
    uploadMessage.value = '开始上传文件到MinIO...'
    uploadProgress.value = 30
    
    // 步骤2: 直接上传文件到MinIO（前端直传）
    await axios.put(presignedUrl, selectedFile.value, {
      headers: {
        'Content-Type': selectedFile.value.type
      },
      onUploadProgress: (progressEvent) => {
        if (progressEvent.total) {
          const percent = Math.round((progressEvent.loaded * 100) / progressEvent.total)
          uploadProgress.value = 30 + percent * 0.7 // 30-100%
          uploadMessage.value = `上传中... ${percent}%`
        }
      }
    })
    
    uploadMessage.value = '文件上传完成'
    uploadProgress.value = 100
    uploadStatus.value = 'success'
    uploadComplete.value = true
    
    // 从预签名URL中提取文件名
    const url = new URL(presignedUrl)
    const objectName = url.pathname.split('/').pop() || ''
    const fileUrl = `http://127.0.0.1:9000/booksphere-files/${objectName}`
    
    // 步骤3: 提交书籍信息到后端（异步解析）
    parseMessage.value = '提交解析任务到RocketMQ...'
    parseProgress.value = 10
    
    const bookData = {
      ...bookForm,
      fileUrl: fileUrl
    }
    
    const addBookResponse = await axios.post('/api/book/async/add', bookData, {
      headers: {
        'X-User-Id': props.userId.toString()
      }
    })
    
    if (addBookResponse.data.code !== 200) {
      throw new Error(addBookResponse.data.message || '提交解析任务失败')
    }
    
    // 获取书籍ID（假设返回的data是书籍ID）
    bookId.value = addBookResponse.data.data?.id || null
    
    parseMessage.value = '解析任务已提交，等待AI处理...'
    parseProgress.value = 20
    parseStatusText.value = '任务已提交'
    
    // 步骤4: 订阅WebSocket进度
    if (bookId.value && progressWebSocketRef.value) {
      progressWebSocketRef.value.subscribeBookProgress(bookId.value)
    }
    
    // 步骤5: 开始轮询进度（作为WebSocket的备份）
    if (bookId.value) {
      startProgressPolling(bookId.value)
    }
    
    // 转到进度页面
    goToStep(3)
    
    ElMessage.success('上传成功！AI正在解析中，请稍候...')
    
  } catch (error: any) {
    console.error('上传失败:', error)
    ElMessage.error(`上传失败: ${error.message}`)
    
    uploadStatus.value = 'exception'
    parseStatus.value = 'exception'
    parseMessage.value = `上传失败: ${error.message}`
    
  } finally {
    uploading.value = false
  }
}

const startProgressPolling = (pollBookId: number) => { // 🟢 修复重名
  const pollInterval = setInterval(async () => {
    try {
      const response = await axios.get(`/api/book/async/progress/${pollBookId}`)
      
      if (response.data.code === 200) {
        const progressInfo = response.data.data
        if (progressInfo && typeof progressInfo === 'string') {
          const [progressStr, message] = progressInfo.split(':', 2)
          const progress = parseInt(progressStr) || 0
          
          // 更新进度
          parseProgress.value = progress
          parseMessage.value = message || '处理中...'
          
          // 更新状态文本
          if (progress < 10) {
            parseStatusText.value = '等待调度'
          } else if (progress < 40) {
            parseStatusText.value = '解析PDF'
          } else if (progress < 70) {
            parseStatusText.value = '向量化处理'
          } else if (progress < 90) {
            parseStatusText.value = '存储向量'
          } else if (progress < 100) {
            parseStatusText.value = '生成摘要'
          } else if (progress === 100) {
            parseStatusText.value = '解析完成'
            parseStatus.value = 'success'
            parseComplete.value = true
            clearInterval(pollInterval)
          }
          
          // 更新状态颜色
          if (progress === 100) {
            parseStatus.value = 'success'
          } else if (progress > 0) {
            parseStatus.value = 'warning'
          }
        }
      }
      
      // 如果解析完成，停止轮询
      if (parseComplete.value) {
        clearInterval(pollInterval)
      }
      
    } catch (error) {
      console.error('轮询进度失败:', error)
    }
  }, 3000) // 每3秒轮询一次
}

// 🟢 修复2: 把参数名从 bookId 改为 incomingBookId 避免覆盖外层的 bookId ref
const handleProgressUpdate = (incomingBookId: number, progress: number, message: string) => {
  if (incomingBookId === bookId.value) {
    parseProgress.value = progress
    parseMessage.value = message
    websocketConnected.value = true
    
    // 更新状态文本
    if (progress < 10) {
      parseStatusText.value = '等待调度'
    } else if (progress < 40) {
      parseStatusText.value = '解析PDF'
    } else if (progress < 70) {
      parseStatusText.value = '向量化处理'
    } else if (progress < 90) {
      parseStatusText.value = '存储向量'
    } else if (progress < 100) {
      parseStatusText.value = '生成摘要'
    } else if (progress === 100) {
      parseStatusText.value = '解析完成'
      parseStatus.value = 'success'
      parseComplete.value = true
    }
  }
}

// 🟢 修复3: 把参数名从 bookId 改为 incomingBookId
const handleParseComplete = (incomingBookId: number) => {
  if (incomingBookId === bookId.value) {
    parseProgress.value = 100
    parseStatus.value = 'success'
    parseMessage.value = '解析完成！'
    parseStatusText.value = '解析完成'
    parseComplete.value = true
    
    ElMessage.success('书籍解析完成！')
    emit('success')
  }
}

// 🟢 修复4: 把参数名从 bookId 改为 incomingBookId
const handleParseError = (incomingBookId: number, error: string) => {
  if (incomingBookId === bookId.value) {
    parseStatus.value = 'exception'
    parseMessage.value = `解析失败: ${error}`
    parseStatusText.value = '解析失败'
    
    ElMessage.error(`解析失败: ${error}`)
  }
}

const copyBookId = () => {
  if (bookId.value) {
    navigator.clipboard.writeText(bookId.value.toString())
      .then(() => {
        ElMessage.success('书籍ID已复制到剪贴板')
      })
      .catch(() => {
        ElMessage.error('复制失败')
      })
  }
}

const goToBookShelf = () => {
  emit('success')
}

const uploadAnother = () => {
  // 重置状态
  currentStep.value = 1
  selectedFile.value = null
  uploading.value = false
  uploadComplete.value = false
  uploadProgress.value = 0
  uploadStatus.value = 'success'
  uploadMessage.value = '等待上传...'
  parseProgress.value = 0
  parseStatus.value = 'warning'
  parseMessage.value = '等待文件上传完成...'
  parseStatusText.value = '等待中'
  parseComplete.value = false
  startTime.value = 0
  bookId.value = null
  
  // 重置表单
  bookForm.title = ''
  bookForm.author = ''
  bookForm.category = ''
  bookForm.cover = ''
  
  // 取消订阅
  if (bookId.value && progressWebSocketRef.value) {
    progressWebSocketRef.value.unsubscribeBookProgress(bookId.value)
  }
}

const openBookDetails = (id: number) => {
  ElMessage.info(`打开书籍详情: ${id}`)
  // 这里可以跳转到书籍详情页
}

const openChat = (id: number) => {
  ElMessage.info(`开始对话: ${id}`)
  // 这里可以打开AI对话界面
}

// 生命周期
onMounted(() => {
  // 检查WebSocket连接状态
  setTimeout(() => {
    if (progressWebSocketRef.value) {
      websocketConnected.value = progressWebSocketRef.value.isConnected
    }
  }, 1000)
})
</script>

<style scoped>
.async-upload-container {
  max-width: 800px;
  margin: 0 auto;
}

.upload-card {
  margin-bottom: 30px;
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.card-title {
  font-weight: bold;
  font-size: 18px;
}

.upload-steps {
  margin-top: 20px;
}

.step {
  display: flex;
  margin-bottom: 30px;
  padding-bottom: 20px;
  border-bottom: 1px solid #eee;
  opacity: 0.6;
  transition: all 0.3s ease;
}

.step.active {
  opacity: 1;
}

.step.completed {
  opacity: 0.8;
}

.step-number {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  background-color: #e0e0e0;
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: bold;
  margin-right: 20px;
  flex-shrink: 0;
}

.step.active .step-number {
  background-color: #409eff;
  color: white;
}

.step.completed .step-number {
  background-color: #67c23a;
  color: white;
}

.step-content {
  flex: 1;
}

.step-content h4 {
  margin: 0 0 5px 0;
  font-size: 16px;
  font-weight: bold;
}

.step-content p {
  margin: 0 0 15px 0;
  color: #666;
  font-size: 14px;
}

.step-action {
  margin-top: 15px;
}

.file-info {
  display: flex;
  align-items: center;
  gap: 10px;
  margin: 15px 0;
  padding: 10px;
  background-color: #f5f7fa;
  border-radius: 4px;
}

.file-info .el-icon {
  color: #409eff;
}

.book-form {
  margin-top: 20px;
}

.step-buttons {
  display: flex;
  gap: 10px;
  margin-top: 20px;
}

.progress-section {
  margin-bottom: 25px;
  padding: 20px;
  background-color: #f9f9f9;
  border-radius: 8px;
  border: 1px solid #e4e7ed;
}

.progress-header {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 15px;
  font-weight: bold;
}

.progress-header .el-icon {
  font-size: 18px;
}

.upload-progress,
.parse-progress {
  margin-bottom: 10px;
}

.progress-message {
  font-size: 14px;
  color: #666;
  margin-top: 5px;
}

.progress-details {
  margin-top: 15px;
  padding-top: 15px;
  border-top: 1px dashed #dcdfe6;
}

.detail-item {
  display: flex;
  align-items: center;
  margin-bottom: 8px;
  font-size: 14px;
}

.detail-label {
  color: #909399;
  min-width: 80px;
}

.detail-value {
  color: #303133;
  margin-right: 10px;
}

.websocket-status {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 20px;
  padding: 10px;
  background-color: #f0f9ff;
  border-radius: 4px;
}

.status-text {
  font-size: 14px;
  color: #666;
}

.upload-demo {
  width: 100%;
}
</style>