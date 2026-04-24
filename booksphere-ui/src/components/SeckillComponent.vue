<template>
  <div class="seckill-container">
    <!-- 秒杀活动列表 -->
    <div class="seckill-list" v-if="!showDetail">
      <el-card class="seckill-card" v-for="item in seckillList" :key="item.id">
        <template #header>
          <div class="card-header">
            <span class="seckill-title">{{ item.title }}</span>
            <el-tag :type="getStatusType(item.status)" size="small">
              {{ getStatusText(item.status) }}
            </el-tag>
          </div>
        </template>
        
        <div class="seckill-content">
          <div class="seckill-image">
            <el-image 
              :src="item.cover" 
              fit="cover" 
              class="cover-image"
              :preview-src-list="[item.cover]"
            >
              <template #error>
                <div class="image-error">
                  <el-icon><Picture /></el-icon>
                  <span>暂无封面</span>
                </div>
              </template>
            </el-image>
          </div>
          
          <div class="seckill-info">
            <div class="price-info">
              <span class="seckill-price">¥{{ item.seckillPrice }}</span>
              <span class="original-price">¥{{ item.originalPrice }}</span>
              <span class="discount">
                省{{ (item.originalPrice - item.seckillPrice).toFixed(2) }}元
              </span>
            </div>
            
            <div class="stock-info">
              <span class="stock-label">库存：</span>
              <el-progress 
                :percentage="getStockPercentage(item)" 
                :show-text="false"
                :stroke-width="8"
                class="stock-progress"
              />
              <span class="stock-count">{{ item.stock }}件</span>
            </div>
            
            <div class="time-info">
              <div class="time-item">
                <el-icon><Clock /></el-icon>
                <span>开始：{{ formatTime(item.startTime) }}</span>
              </div>
              <div class="time-item">
                <el-icon><Clock /></el-icon>
                <span>结束：{{ formatTime(item.endTime) }}</span>
              </div>
            </div>
            
            <div class="action-buttons">
              <el-button 
                type="danger" 
                size="large" 
                :disabled="!canSeckill(item)"
                @click="goToSeckillDetail(item.id)"
                class="seckill-button"
              >
                {{ getButtonText(item) }}
              </el-button>
              
              <el-button 
                type="info" 
                size="large" 
                @click="viewDetail(item.id)"
                plain
              >
                查看详情
              </el-button>
            </div>
          </div>
        </div>
      </el-card>
    </div>
    
    <!-- 秒杀详情页 -->
    <div class="seckill-detail" v-if="showDetail && currentSeckill">
      <el-card class="detail-card">
        <template #header>
          <div class="detail-header">
            <el-button type="text" @click="backToList">
              <el-icon><ArrowLeft /></el-icon>
              返回列表
            </el-button>
            <span class="detail-title">{{ currentSeckill.title }}</span>
          </div>
        </template>
        
        <div class="detail-content">
          <!-- 倒计时 -->
          <div class="countdown-section" v-if="!isSeckillActive">
            <div class="countdown-title">距离秒杀开始还有</div>
            <div class="countdown-timer">
              <div class="countdown-item">
                <span class="countdown-number">{{ countdown.days }}</span>
                <span class="countdown-label">天</span>
              </div>
              <div class="countdown-separator">:</div>
              <div class="countdown-item">
                <span class="countdown-number">{{ countdown.hours }}</span>
                <span class="countdown-label">时</span>
              </div>
              <div class="countdown-separator">:</div>
              <div class="countdown-item">
                <span class="countdown-number">{{ countdown.minutes }}</span>
                <span class="countdown-label">分</span>
              </div>
              <div class="countdown-separator">:</div>
              <div class="countdown-item">
                <span class="countdown-number">{{ countdown.seconds }}</span>
                <span class="countdown-label">秒</span>
              </div>
            </div>
          </div>
          
          <!-- 秒杀进行中 -->
          <div class="seckill-active" v-if="isSeckillActive">
            <div class="active-header">
              <h3>🔥 秒杀进行中 🔥</h3>
              <el-tag type="danger" size="large">限时抢购</el-tag>
            </div>
            
            <div class="price-display">
              <div class="seckill-price-display">
                <span class="price-label">秒杀价</span>
                <span class="price-value">¥{{ currentSeckill.seckillPrice }}</span>
              </div>
              <div class="original-price-display">
                <span class="price-label">原价</span>
                <span class="price-value">¥{{ currentSeckill.originalPrice }}</span>
              </div>
            </div>
            
            <!-- 库存进度 -->
            <div class="stock-progress-section">
              <div class="stock-header">
                <span>剩余库存</span>
                <span>{{ currentStock }}/{{ currentSeckill.stock + currentSeckill.sold }}</span>
              </div>
              <el-progress 
                :percentage="getStockPercentage(currentSeckill)" 
                :stroke-width="16"
                :show-text="false"
                class="detail-progress"
              />
              <div class="stock-tip">已抢{{ currentSeckill.sold }}件，剩余{{ currentStock }}件</div>
            </div>
            
            <!-- 秒杀按钮 -->
            <div class="seckill-action">
              <el-button 
                type="danger" 
                size="large" 
                :disabled="!canClickSeckill"
                :loading="seckillLoading"
                @click="startSeckill"
                class="seckill-action-button"
              >
                {{ seckillButtonText }}
              </el-button>
              
              <div class="seckill-tips">
                <el-icon><InfoFilled /></el-icon>
                <span>每人限购1件，15分钟内完成支付</span>
              </div>
            </div>
            
            <!-- 秒杀规则 -->
            <div class="seckill-rules">
              <h4>📋 秒杀规则</h4>
              <ul>
                <li>每人限购1件，多拍无效</li>
                <li>秒杀成功后请在15分钟内完成支付</li>
                <li>超时未支付订单将自动取消</li>
                <li>如遇网络问题，请刷新页面重试</li>
                <li>禁止使用任何作弊手段，一经发现永久封号</li>
              </ul>
            </div>
          </div>
          
          <!-- 秒杀结果 -->
          <div class="seckill-result" v-if="showResult">
            <div class="result-card" :class="resultClass">
              <div class="result-icon">
                <el-icon v-if="seckillResult.success"><CircleCheck /></el-icon>
                <el-icon v-else><CircleClose /></el-icon>
              </div>
              <div class="result-content">
                <h3>{{ seckillResult.message }}</h3>
                <div class="result-details" v-if="seckillResult.success">
                  <p>订单号：{{ seckillResult.orderNo }}</p>
                  <p>请在15分钟内完成支付</p>
                  <div class="result-actions">
                    <el-button type="primary" @click="goToOrder(seckillResult.orderNo)">
                      立即支付
                    </el-button>
                    <el-button @click="viewOrderDetail(seckillResult.orderNo)">
                      查看订单
                    </el-button>
                  </div>
                </div>
                <div class="result-actions" v-else>
                  <el-button @click="retrySeckill">重新抢购</el-button>
                  <el-button type="primary" @click="backToList">查看其他活动</el-button>
                </div>
              </div>
            </div>
          </div>
        </div>
      </el-card>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted, onUnmounted, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Picture,
  Clock,
  ArrowLeft,
  InfoFilled,
  CircleCheck,
  CircleClose
} from '@element-plus/icons-vue'
import axios from 'axios'

// Props
const props = defineProps<{
  userId: number
}>()

// Emits
const emit = defineEmits<{
  'order-created': [orderNo: string]
  'view-order': [orderNo: string]
}>()

// State
const seckillList = ref<any[]>([])
const showDetail = ref(false)
const currentSeckill = ref<any>(null)
const isSeckillActive = ref(false)
const seckillLoading = ref(false)
const showResult = ref(false)
const seckillResult = reactive({
  success: false,
  message: '',
  orderNo: ''
})

// 倒计时
const countdown = reactive({
  days: 0,
  hours: 0,
  minutes: 0,
  seconds: 0
})

let countdownTimer: number | null = null
let stockTimer: number | null = null

// 计算属性
const currentStock = computed(() => {
  if (!currentSeckill.value) return 0
  return currentSeckill.value.stock || 0
})

const canClickSeckill = computed(() => {
  return isSeckillActive.value && 
         currentStock.value > 0 && 
         !seckillLoading.value &&
         !showResult.value
})

const seckillButtonText = computed(() => {
  if (seckillLoading.value) return '抢购中...'
  if (currentStock.value <= 0) return '已售罄'
  return '立即抢购'
})

const resultClass = computed(() => {
  return seckillResult.success ? 'success' : 'error'
})

// 方法
const loadSeckillList = async () => {
  try {
    const response = await axios.get('/api/seckill/list')
    if (response.data.code === 200) {
      seckillList.value = response.data.data || []
    }
  } catch (error) {
    console.error('加载秒杀列表失败:', error)
    ElMessage.error('加载秒杀列表失败')
  }
}

const loadSeckillDetail = async (seckillId: number) => {
  try {
    const response = await axios.get(`/api/seckill/detail/${seckillId}`)
    if (response.data.code === 200) {
      currentSeckill.value = response.data.data
      updateSeckillStatus()
      startCountdown()
      startStockPolling()
    }
  } catch (error) {
    console.error('加载秒杀详情失败:', error)
    ElMessage.error('加载秒杀详情失败')
  }
}

const updateSeckillStatus = () => {
  if (!currentSeckill.value) return
  
  const now = new Date().getTime()
  const startTime = new Date(currentSeckill.value.startTime).getTime()
  const endTime = new Date(currentSeckill.value.endTime).getTime()
  
  isSeckillActive.value = now >= startTime && now < endTime
}

const startCountdown = () => {
  if (!currentSeckill.value || isSeckillActive.value) return
  
  const updateCountdown = () => {
    const now = new Date().getTime()
    const startTime = new Date(currentSeckill.value.startTime).getTime()
    const diff = startTime - now
    
    if (diff <= 0) {
      isSeckillActive.value = true
      if (countdownTimer) {
        clearInterval(countdownTimer)
        countdownTimer = null
      }
      return
    }
    
    const days = Math.floor(diff / (1000 * 60 * 60 * 24))
    const hours = Math.floor((diff % (1000 * 60 * 60 * 24)) / (1000 * 60 * 60))
    const minutes = Math.floor((diff % (1000 * 60 * 60)) / (1000 * 60))
    const seconds = Math.floor((diff % (1000 * 60)) / 1000)
    
    countdown.days = days
    countdown.hours = hours.toString().padStart(2, '0')
    countdown.minutes = minutes.toString().padStart(2, '0')
    countdown.seconds = seconds.toString().padStart(2, '0')
  }
  
  updateCountdown()
  countdownTimer = setInterval(updateCountdown, 1000)
}

const startStockPolling = () => {
  if (!currentSeckill.value || !isSeckillActive.value) return
  
  const pollStock = async () => {
    try {
      const response = await axios.get(`/api/seckill/detail/${currentSeckill.value.id}`)
      if (response.data.code === 200 && response.data.data) {
        currentSeckill.value.stock = response.data.data.stock
        currentSeckill.value.sold = response.data.data.sold
        
        // 如果库存为0，停止轮询
        if (currentSeckill.value.stock <= 0) {
          if (stockTimer) {
            clearInterval(stockTimer)
            stockTimer = null
          }
        }
      }
    } catch (error) {
      console.error('轮询库存失败:', error)
    }
  }
  
  pollStock()
  stockTimer = setInterval(pollStock, 3000) // 每3秒轮询一次
}

const startSeckill = async () => {
  if (!currentSeckill.value || !props.userId) {
    ElMessage.warning('请先登录')
    return
  }
  
  seckillLoading.value = true
  showResult.value = false
  
  try {
    // 1. 获取动态路径
    const pathResponse = await axios.get(
      `/api/seckill/path/${currentSeckill.value.id}`,
      { headers: { 'X-User-Id': props.userId.toString() } }
    )
    
    if (pathResponse.data.code !== 200) {
      throw new Error(pathResponse.data.message || '获取秒杀路径失败')
    }
    
    const dynamicPath = pathResponse.data.data
    
    // 2. 执行秒杀
    const seckillRequest = {
      seckillId: currentSeckill.value.id,
      path: dynamicPath
    }
    
    const seckillResponse = await axios.post(
      '/api/seckill/execute',
      seckillRequest,
      { headers: { 'X-User-Id': props.userId.toString() } }
    )
    
    if (seckillResponse.data.code === 200) {
      const result = seckillResponse.data.data
      seckillResult.success = result.success
      seckillResult.message = result.message
      seckillResult.orderNo = result.orderNo || ''
      
      if (result.success) {
        ElMessage.success('抢购成功！')
        emit('order-created', result.orderNo)
      }
    } else {
      seckillResult.success = false
      seckillResult.message = seckillResponse.data.message || '抢购失败'
      ElMessage.error(seckillResult.message)
    }
    
    showResult.value = true
    
    // 更新库存
    loadSeckillDetail(currentSeckill.value.id)
    
  } catch (error: any) {
    console.error('秒杀失败:', error)
    seckillResult.success = false
    seckillResult.message = error.response?.data?.message || error.message || '系统异常'
    showResult.value = true
    ElMessage.error(seckillResult.message)
  } finally {
    seckillLoading.value = false
  }
}

const goToSeckillDetail = (seckillId: number) => {
  showDetail.value = true
  loadSeckillDetail(seckillId)
}

const viewDetail = (seckillId: number) => {
  // 这里可以跳转到书籍详情页
  ElMessage.info(`查看书籍详情: ${seckillId}`)
}

const backToList = () => {
  showDetail.value = false
  showResult.value = false
  currentSeckill.value = null
  
  if (countdownTimer) {
    clearInterval(countdownTimer)
    countdownTimer = null
  }
  
  if (stockTimer) {
    clearInterval(stockTimer)
    stockTimer = null
  }
}

const retrySeckill = () => {
  showResult.value = false
}

const goToOrder = (orderNo: string) => {
  emit('view-order', orderNo)
}

const viewOrderDetail = (orderNo: string) => {
  // 查询订单详情
  axios.get(`/api/seckill/result/${orderNo}`, {
    headers: { 'X-User-Id': props.userId.toString() }
  }).then(response => {
    if (response.data.code === 200) {
      const order = response.data.data
      ElMessageBox.alert(
        `订单状态：${order.orderStatusDesc}<br>订单号：${orderNo}`,
        '订单详情',
        {
          dangerouslyUseHTMLString: true,
          confirmButtonText: '确定'
        }
      )
    }
  })
}

const getStatusType = (status: number) => {
  switch (status) {
    case 0: return 'info'
    case 1: return 'success'
    case 2: return 'warning'
    default: return 'info'
  }
}

const getStatusText = (status: number) => {
  switch (status) {
    case 0: return '未开始'
    case 1: return '进行中'
    case 2: return '已结束'
    default: return '未知'
  }
}

const getStockPercentage = (item: any) => {
  const total = item.stock + item.sold
  if (total === 0) return 0
  return Math.round((item.sold / total) * 100)
}

const canSeckill = (item: any) => {
  const now = new Date()
  const startTime = new Date(item.startTime)
  const endTime = new Date(item.endTime)
  return now >= startTime && now < endTime && item.stock > 0
}

const getButtonText = (item: any) => {
  if (!canSeckill(item)) {
    if (item.stock <= 0) return '已售罄'
    const now = new Date()
    const startTime = new Date(item.startTime)
    if (now < startTime) return '即将开始'
    return '已结束'
  }
  return '立即抢购'
}

const formatTime = (timeStr: string) => {
  const date = new Date(timeStr)
  return date.toLocaleString('zh-CN', {
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit'
  })
}

// 生命周期
onMounted(() => {
  loadSeckillList()
})

onUnmounted(() => {
  if (countdownTimer) {
    clearInterval(countdownTimer)
  }
  if (stockTimer) {
    clearInterval(stockTimer)
  }
})
</script>

<style scoped>
.seckill-container {
  max-width: 1200px;
  margin: 0 auto;
  padding: 20px;
}

.seckill-list {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(350px, 1fr));
  gap: 20px;
}

.seckill-card {
  transition: all 0.3s ease;
}

.seckill-card:hover {
  transform: translateY(-5px);
  box-shadow: 0 10px 20px rgba(0, 0, 0, 0.1);
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.seckill-title {
  font-weight: bold;
  font-size: 16px;
}

.seckill-content {
  display: flex;
  gap: 15px;
}

.seckill-image {
  width: 120px;
  height: 160px;
  flex-shrink: 0;
}

.cover-image {
  width: 100%;
  height: 100%;
  border-radius: 4px;
  overflow: hidden;
}

.image-error {
  width: 100%;
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  background-color: #f5f7fa;
  color: #909399;
}

.image-error .el-icon {
  font-size: 40px;
  margin-bottom: 10px;
}

.seckill-info {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.price-info {
  display: flex;
  align-items: baseline;
  gap: 10px;
}

.seckill-price {
  font-size: 24px;
  font-weight: bold;
  color: #f56c6c;
}

.original-price {
  font-size: 14px;
  color: #909399;
  text-decoration: line-through;
}

.discount {
  font-size: 12px;
  color: #67c23a;
  background-color: #f0f9eb;
  padding: 2px 6px;
  border-radius: 10px;
}

.stock-info {
  display: flex;
  align-items: center;
  gap: 10px;
}

.stock-label {
  font-size: 14px;
  color: #606266;
}

.stock-progress {
  flex: 1;
}

.stock-count {
  font-size: 14px;
  color: #f56c6c;
  min-width: 50px;
}

.time-info {
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.time-item {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  color: #909399;
}

.time-item .el-icon {
  font-size: 14px;
}

.action-buttons {
  display: flex;
  gap: 10px;
  margin-top: 10px;
}

.seckill-button {
  flex: 1;
}

/* 详情页样式 */
.seckill-detail {
  max-width: 800px;
  margin: 0 auto;
}

.detail-header {
  display: flex;
  align-items: center;
  gap: 20px;
}

.detail-title {
  font-size: 20px;
  font-weight: bold;
}

.countdown-section {
  text-align: center;
  padding: 30px;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  border-radius: 8px;
  color: white;
  margin-bottom: 30px;
}

.countdown-title {
  font-size: 18px;
  margin-bottom: 20px;
}

.countdown-timer {
  display: flex;
  justify-content: center;
  align-items: center;
  gap: 10px;
}

.countdown-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  min-width: 60px;
}

.countdown-number {
  font-size: 36px;
  font-weight: bold;
  background: rgba(255, 255, 255, 0.2);
  padding: 10px;
  border-radius: 4px;
  min-width: 50px;
  text-align: center;
}

.countdown-label {
  font-size: 12px;
  margin-top: 5px;
}

.countdown-separator {
  font-size: 24px;
  font-weight: bold;
  margin-bottom: 20px;
}

/* 秒杀进行中样式 */
.active-header {
  text-align: center;
  margin-bottom: 30px;
}

.active-header h3 {
  font-size: 24px;
  color: #f56c6c;
  margin-bottom: 10px;
}

.price-display {
  display: flex;
  justify-content: center;
  gap: 50px;
  margin-bottom: 30px;
}

.seckill-price-display,
.original-price-display {
  display: flex;
  flex-direction: column;
  align-items: center;
}

.price-label {
  font-size: 14px;
  color: #909399;
  margin-bottom: 5px;
}

.price-value {
  font-size: 32px;
  font-weight: bold;
}

.seckill-price-display .price-value {
  color: #f56c6c;
}

.original-price-display .price-value {
  color: #909399;
  text-decoration: line-through;
}

.stock-progress-section {
  margin-bottom: 30px;
}

.stock-header {
  display: flex;
  justify-content: space-between;
  margin-bottom: 10px;
  font-size: 14px;
  color: #606266;
}

.detail-progress {
  margin-bottom: 10px;
}

.stock-tip {
  text-align: center;
  font-size: 14px;
  color: #909399;
}

.seckill-action {
  text-align: center;
  margin-bottom: 30px;
}

.seckill-action-button {
  width: 200px;
  height: 60px;
  font-size: 20px;
  margin-bottom: 15px;
}

.seckill-tips {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  color: #909399;
  font-size: 14px;
}

.seckill-rules {
  background-color: #f5f7fa;
  padding: 20px;
  border-radius: 8px;
}

.seckill-rules h4 {
  margin-top: 0;
  margin-bottom: 15px;
  color: #303133;
}

.seckill-rules ul {
  margin: 0;
  padding-left: 20px;
  color: #606266;
}

.seckill-rules li {
  margin-bottom: 8px;
  line-height: 1.5;
}

/* 结果样式 */
.seckill-result {
  margin-top: 30px;
}

.result-card {
  padding: 30px;
  border-radius: 8px;
  text-align: center;
  border: 2px solid;
}

.result-card.success {
  border-color: #67c23a;
  background-color: #f0f9eb;
}

.result-card.error {
  border-color: #f56c6c;
  background-color: #fef0f0;
}

.result-icon {
  font-size: 60px;
  margin-bottom: 20px;
}

.result-card.success .result-icon {
  color: #67c23a;
}

.result-card.error .result-icon {
  color: #f56c6c;
}

.result-content h3 {
  margin-top: 0;
  margin-bottom: 20px;
  font-size: 24px;
}

.result-details {
  margin-bottom: 20px;
}

.result-details p {
  margin: 10px 0;
  color: #606266;
}

.result-actions {
  display: flex;
  justify-content: center;
  gap: 20px;
  margin-top: 20px;
}

/* 响应式设计 */
@media (max-width: 768px) {
  .seckill-list {
    grid-template-columns: 1fr;
  }
  
  .seckill-content {
    flex-direction: column;
  }
  
  .seckill-image {
    width: 100%;
    height: 200px;
  }
  
  .price-display {
    flex-direction: column;
    gap: 20px;
  }
  
  .countdown-timer {
    flex-wrap: wrap;
  }
  
  .result-actions {
    flex-direction: column;
    gap: 10px;
  }
}
</style>