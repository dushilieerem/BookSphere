<template>
  <div class="progress-notification" v-if="showNotification">
    <el-alert
      :title="notificationTitle"
      :type="notificationType"
      :description="notificationMessage"
      show-icon
      :closable="false"
      class="progress-alert"
    >
      <template #default>
        <div class="progress-details">
          <div class="progress-bar-container">
            <el-progress
              :percentage="currentProgress"
              :status="progressStatus"
              :stroke-width="8"
              :show-text="true"
              class="progress-bar"
            />
          </div>
          <div class="progress-message">{{ currentMessage }}</div>
          <div class="progress-actions" v-if="showActions">
            <el-button size="small" @click="openBookDetails">查看详情</el-button>
            <el-button size="small" type="primary" @click="openChat" v-if="isComplete">
              开始对话
            </el-button>
          </div>
        </div>
      </template>
    </el-alert>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, onUnmounted, watch } from 'vue'
import { ElMessage } from 'element-plus'

interface ProgressData {
  type: string
  bookId: number
  progress: number
  message: string
  timestamp: number
  error?: string
}

// Props
const props = defineProps<{
  userId: number
}>()

// Emits
const emit = defineEmits<{
  'progress-update': [bookId: number, progress: number, message: string]
  'parse-complete': [bookId: number]
  'parse-error': [bookId: number, error: string]
  'open-book': [bookId: number]
  'open-chat': [bookId: number]
}>()

// State
const socket = ref<WebSocket | null>(null)
const isConnected = ref(false)
const showNotification = ref(false)
const currentBookId = ref<number | null>(null)
const currentProgress = ref(0)
const currentMessage = ref('')
const notificationTitle = ref('')
const notificationMessage = ref('')
const notificationType = ref<'info' | 'success' | 'warning' | 'error'>('info')
const progressStatus = ref<'success' | 'exception' | 'warning'>('success')
const showActions = ref(false)
const isComplete = ref(false)

// 订阅的书籍列表
const subscribedBooks = ref<Set<number>>(new Set())

// 连接WebSocket
const connectWebSocket = () => {
  if (!props.userId) {
    console.warn('未提供用户ID，无法连接WebSocket')
    return
  }

  try {
    // 使用SockJS兼容性更好
    const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
    const host = window.location.host
    const wsUrl = `${protocol}//${host}/api/ws/book-progress/websocket`
    
    // 实际项目中应该使用SockJS，这里简化处理
    socket.value = new WebSocket(wsUrl)
    
    socket.value.onopen = () => {
      console.log('✅ WebSocket连接成功')
      isConnected.value = true
      
      // 发送身份验证
      const authMessage = {
        type: 'AUTH',
        userId: props.userId
      }
      socket.value?.send(JSON.stringify(authMessage))
    }
    
    socket.value.onmessage = (event) => {
      try {
        const data: ProgressData = JSON.parse(event.data)
        handleProgressMessage(data)
      } catch (error) {
        console.error('解析WebSocket消息失败:', error)
      }
    }
    
    socket.value.onerror = (error) => {
      console.error('❌ WebSocket连接错误:', error)
      isConnected.value = false
    }
    
    socket.value.onclose = () => {
      console.log('🔌 WebSocket连接关闭')
      isConnected.value = false
      
      // 5秒后重连
      setTimeout(() => {
        if (!isConnected.value) {
          console.log('🔄 尝试重新连接WebSocket...')
          connectWebSocket()
        }
      }, 5000)
    }
    
  } catch (error) {
    console.error('❌ 创建WebSocket连接失败:', error)
  }
}

// 处理进度消息
const handleProgressMessage = (data: ProgressData) => {
  console.log('📨 收到进度消息:', data)
  
  const { type, bookId, progress, message, error } = data
  
  // 更新当前状态
  currentBookId.value = bookId
  currentProgress.value = progress
  currentMessage.value = message
  
  // 触发事件
  emit('progress-update', bookId, progress, message)
  
  switch (type) {
    case 'PROGRESS':
      showProgressNotification(bookId, progress, message)
      break
      
    case 'COMPLETE':
      showCompleteNotification(bookId, message)
      emit('parse-complete', bookId)
      break
      
    case 'ERROR':
      showErrorNotification(bookId, error || message)
      emit('parse-error', bookId, error || message)
      break
  }
}

// 显示进度通知
const showProgressNotification = (bookId: number, progress: number, message: string) => {
  notificationTitle.value = `书籍解析中 (${progress}%)`
  notificationMessage.value = `书籍ID: ${bookId}`
  notificationType.value = 'info'
  progressStatus.value = progress === 100 ? 'success' : 'warning'
  showNotification.value = true
  showActions.value = false
  isComplete.value = false
  
  // 10秒后自动隐藏（除非是最后阶段）
  if (progress < 90) {
    setTimeout(() => {
      if (currentBookId.value === bookId && currentProgress.value === progress) {
        showNotification.value = false
      }
    }, 10000)
  }
}

// 显示完成通知
const showCompleteNotification = (bookId: number, message: string) => {
  notificationTitle.value = '🎉 解析完成！'
  notificationMessage.value = `书籍ID: ${bookId} - ${message}`
  notificationType.value = 'success'
  progressStatus.value = 'success'
  showNotification.value = true
  showActions.value = true
  isComplete.value = true
  
  // 播放完成音效（可选）
  playCompletionSound()
  
  // 30秒后自动隐藏
  setTimeout(() => {
    if (currentBookId.value === bookId) {
      showNotification.value = false
    }
  }, 30000)
}

// 显示错误通知
const showErrorNotification = (bookId: number, error: string) => {
  notificationTitle.value = '❌ 解析失败'
  notificationMessage.value = `书籍ID: ${bookId} - ${error}`
  notificationType.value = 'error'
  progressStatus.value = 'exception'
  showNotification.value = true
  showActions.value = true
  isComplete.value = false
  
  // 播放错误音效（可选）
  playErrorSound()
  
  // 20秒后自动隐藏
  setTimeout(() => {
    if (currentBookId.value === bookId) {
      showNotification.value = false
    }
  }, 20000)
}

// 订阅书籍进度
const subscribeBookProgress = (bookId: number) => {
  if (!isConnected.value || !socket.value) {
    console.warn('WebSocket未连接，无法订阅')
    return
  }
  
  subscribedBooks.value.add(bookId)
  
  const subscribeMessage = {
    type: 'SUBSCRIBE',
    bookId: bookId
  }
  
  socket.value.send(JSON.stringify(subscribeMessage))
  console.log(`📋 订阅书籍进度: ${bookId}`)
}

// 取消订阅
const unsubscribeBookProgress = (bookId: number) => {
  subscribedBooks.value.delete(bookId)
  
  if (isConnected.value && socket.value) {
    const unsubscribeMessage = {
      type: 'UNSUBSCRIBE',
      bookId: bookId
    }
    
    socket.value.send(JSON.stringify(unsubscribeMessage))
    console.log(`📭 取消订阅书籍进度: ${bookId}`)
  }
}

// 打开书籍详情
const openBookDetails = () => {
  if (currentBookId.value) {
    emit('open-book', currentBookId.value)
    showNotification.value = false
  }
}

// 打开对话
const openChat = () => {
  if (currentBookId.value) {
    emit('open-chat', currentBookId.value)
    showNotification.value = false
  }
}

// 播放完成音效
const playCompletionSound = () => {
  try {
    const audio = new Audio('/notification-success.mp3')
    audio.volume = 0.3
    audio.play().catch(() => {
      // 静默失败
    })
  } catch (error) {
    // 忽略音效错误
  }
}

// 播放错误音效
const playErrorSound = () => {
  try {
    const audio = new Audio('/notification-error.mp3')
    audio.volume = 0.3
    audio.play().catch(() => {
      // 静默失败
    })
  } catch (error) {
    // 忽略音效错误
  }
}

// 手动关闭通知
const closeNotification = () => {
  showNotification.value = false
}

// 生命周期
onMounted(() => {
  connectWebSocket()
})

onUnmounted(() => {
  if (socket.value) {
    socket.value.close()
  }
})

// 暴露方法给父组件
defineExpose({
  subscribeBookProgress,
  unsubscribeBookProgress,
  closeNotification,
  isConnected
})
</script>

<style scoped>
.progress-notification {
  position: fixed;
  top: 20px;
  right: 20px;
  width: 400px;
  z-index: 9999;
  animation: slideIn 0.3s ease-out;
}

@keyframes slideIn {
  from {
    transform: translateX(100%);
    opacity: 0;
  }
  to {
    transform: translateX(0);
    opacity: 1;
  }
}

.progress-alert {
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.15);
  border-radius: 8px;
}

.progress-details {
  margin-top: 10px;
}

.progress-bar-container {
  margin: 10px 0;
}

.progress-bar {
  margin-bottom: 10px;
}

.progress-message {
  font-size: 14px;
  color: #666;
  margin-bottom: 10px;
  line-height: 1.4;
}

.progress-actions {
  display: flex;
  gap: 10px;
  margin-top: 10px;
}
</style>