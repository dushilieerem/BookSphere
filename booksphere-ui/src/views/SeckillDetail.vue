<template>
  <div class="seckill-detail-container">
    <div class="back-bar">
      <el-button text @click="goBack">
        <el-icon><ArrowLeft /></el-icon>
        返回秒杀列表
      </el-button>
    </div>

    <div v-if="loading" class="loading-container">
      <el-skeleton :rows="6" animated />
    </div>

    <div v-else-if="seckill" class="seckill-detail-content">
      <div class="seckill-main">
        <!-- 书籍封面 -->
        <div class="book-cover-section">
          <div class="book-cover">
            <img
              v-if="seckill.bookCover"
              :src="seckill.bookCover"
              :alt="seckill.bookTitle"
            />
            <div v-else class="book-cover-placeholder">
              <span class="cover-text">{{ seckill.bookTitle?.charAt(0) }}</span>
            </div>
          </div>
        </div>

        <!-- 秒杀信息 -->
        <div class="seckill-info-section">
          <h1 class="book-title">{{ seckill.bookTitle }}</h1>
          <p class="book-author">{{ seckill.bookAuthor }}</p>

          <!-- 价格信息 -->
          <div class="price-section">
            <div class="original-price">
              <span class="price-label">原价</span>
              <span class="price-value">¥{{ seckill.originalPrice }}</span>
            </div>
            <div class="seckill-price">
              <span class="price-label">秒杀价</span>
              <span class="price-value">¥{{ seckill.seckillPrice }}</span>
              <span class="discount-tag">
                {{ calculateDiscount(seckill.originalPrice, seckill.seckillPrice) }}折
              </span>
            </div>
          </div>

          <!-- 状态与倒计时 -->
          <div class="status-section">
            <div v-if="seckill.status === 1" class="status-ongoing">
              <el-tag type="danger" size="large">🔥 秒杀进行中</el-tag>
              <div class="countdown-timer">
                <span class="countdown-label">剩余时间：</span>
                <span class="countdown-value">{{ formatRemainingTime() }}</span>
              </div>
            </div>
            <div v-else-if="seckill.status === 0" class="status-upcoming">
              <el-tag type="warning" size="large">⏰ 即将开始</el-tag>
              <div class="countdown-timer">
                <span class="countdown-label">距离开始：</span>
                <span class="countdown-value">{{ formatCountdown() }}</span>
              </div>
            </div>
            <div v-else class="status-ended">
              <el-tag type="info" size="large">✅ 已结束</el-tag>
            </div>
          </div>

          <!-- 库存信息 -->
          <div class="stock-section">
            <div class="stock-info">
              <span class="stock-label">库存：</span>
              <span class="stock-value">
                {{ seckill.stock }} / {{ (seckill as any).totalStock || seckill.stock }}
              </span>
            </div>
            <el-progress
              :percentage="
                Math.round(
                  (seckill.stock / ((seckill as any).totalStock || seckill.stock)) * 100
                )
              "
              :color="getProgressColor(seckill.stock, (seckill as any).totalStock || seckill.stock)"
              :show-text="false"
            />
          </div>

          <!-- 时间信息 -->
          <div class="time-section">
            <div class="time-item">
              <el-icon><Clock /></el-icon>
              <span>开始时间：{{ formatDateTime(seckill.startTime) }}</span>
            </div>
            <div class="time-item">
              <el-icon><Clock /></el-icon>
              <span>结束时间：{{ formatDateTime(seckill.endTime) }}</span>
            </div>
          </div>

          <!-- 限购信息 -->
          <div class="limit-section">
            <el-alert
              :title="`每人限购 ${seckill.limitPerUser} 件`"
              type="info"
              :closable="false"
              show-icon
            />
          </div>

          <!-- 抢购按钮 -->
          <div class="action-section">
            <el-button
              v-if="seckill.status === 1 && seckill.stock > 0"
              type="danger"
              size="large"
              class="seckill-btn"
              :loading="seckillLoading"
              :disabled="hasPurchased"
              @click="handleSeckill"
            >
              {{ hasPurchased ? '已抢购' : '立即抢购' }}
            </el-button>

            <el-button
              v-else-if="seckill.status === 0"
              type="info"
              size="large"
              class="seckill-btn"
              disabled
            >
              即将开始，敬请期待
            </el-button>

            <el-button
              v-else
              type="info"
              size="large"
              class="seckill-btn"
              disabled
            >
              秒杀已结束
            </el-button>
          </div>
        </div>
      </div>

      <!-- 书籍详情 -->
      <div class="book-detail-section">
        <el-card class="detail-card">
          <template #header>
            <h3>📖 书籍详情</h3>
          </template>
          <p>{{ bookDetail?.description || '暂无详情' }}</p>
        </el-card>
      </div>

      <!-- 秒杀规则 -->
      <div class="rules-section">
        <el-card class="rules-card">
          <template #header>
            <h3>📋 秒杀规则</h3>
          </template>
          <ul class="rules-list">
            <li>每人限购 {{ seckill.limitPerUser }} 件</li>
            <li>秒杀成功后请在 30 分钟内完成支付</li>
            <li>逾期未支付订单将自动取消</li>
            <li>秒杀商品不支持退换</li>
            <li>如有疑问请联系客服</li>
          </ul>
        </el-card>
      </div>
    </div>

    <div v-else class="error-state">
      <div class="error-icon">😕</div>
      <h3>秒杀活动不存在</h3>
      <el-button type="primary" @click="goBack">返回秒杀列表</el-button>
    </div>

    <!-- 秒杀结果对话框 -->
    <el-dialog v-model="showResultDialog" :title="resultDialogTitle" width="500px">
      <div class="result-content">
        <div v-if="seckillResult.success" class="result-success">
          <div class="result-icon">🎉</div>
          <h3>恭喜！抢购成功</h3>
          <p>您已成功抢购《{{ seckill?.bookTitle }}》</p>
          <div class="result-info">
            <p>订单号：{{ seckillResult.orderNo }}</p>
            <p>价格：¥{{ seckill?.seckillPrice }}</p>
          </div>
        </div>
        <div v-else class="result-fail">
          <div class="result-icon">😔</div>
          <h3>抢购失败</h3>
          <p>{{ seckillResult.message }}</p>
        </div>
      </div>
      <template #footer>
        <el-button @click="showResultDialog = false">关闭</el-button>
        <el-button v-if="seckillResult.success" type="primary">查看订单</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowLeft, Clock } from '@element-plus/icons-vue'
import { seckillApi, type SeckillActivity as BaseSeckillActivity } from '../api/modules/seckill'
import { bookApi, type Book } from '../api/modules/book'

// 扩展类型，添加可能缺失的字段
interface SeckillActivity extends BaseSeckillActivity {
  bookAuthor?: string
  totalStock?: number
}

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const seckill = ref<SeckillActivity | null>(null)
const bookDetail = ref<Book | null>(null)
const seckillLoading = ref(false)
const hasPurchased = ref(false)
const showResultDialog = ref(false)
const seckillResult = ref({
  success: false,
  orderNo: '',
  message: '',
})

let countdownInterval: ReturnType<typeof setInterval> | null = null

// 获取秒杀详情
const fetchSeckillDetail = async () => {
  const seckillId = Number(route.params.id)
  if (!seckillId) return

  loading.value = true
  try {
    const response = await seckillApi.getSeckillDetail(seckillId)
    // 提取实际数据（兼容 AxiosResponse）
    const data = (response as any).data ? (response as any).data : response
    seckill.value = data

    // 获取书籍详情
    if (data?.bookId) {
      try {
        const bookResponse = await bookApi.getBookDetail(data.bookId)
        bookDetail.value = (bookResponse as any).data ? (bookResponse as any).data : bookResponse
      } catch (error) {
        console.error('获取书籍详情失败:', error)
      }
    }
  } catch (error) {
    console.error('获取秒杀详情失败:', error)
    ElMessage.error('获取秒杀详情失败')
  } finally {
    loading.value = false
  }
}

// 执行秒杀
const handleSeckill = async () => {
  if (!seckill.value) return

  try {
    // 获取秒杀路径
    const pathResponse = await seckillApi.getSeckillPath(seckill.value.id)
    const pathData = (pathResponse as any).data ? (pathResponse as any).data : pathResponse
    const path = pathData as string

    seckillLoading.value = true
    const resultResponse = await seckillApi.executeSeckill({
      seckillId: seckill.value.id,
      path: path,
    })
    const result = (resultResponse as any).data ? (resultResponse as any).data : resultResponse

    seckillResult.value = {
      success: result.success,
      orderNo: result.orderNo,
      message: result.message,
    }

    showResultDialog.value = true

    if (result.success) {
      hasPurchased.value = true
      seckill.value.stock--
      ElMessage.success('抢购成功！')
    }
  } catch (error: any) {
    console.error('秒杀失败:', error)
    seckillResult.value = {
      success: false,
      orderNo: '',
      message: error.message || '秒杀失败',
    }
    showResultDialog.value = true
  } finally {
    seckillLoading.value = false
  }
}

// 计算折扣
const calculateDiscount = (original: number, seckillPrice: number) => {
  return ((seckillPrice / original) * 10).toFixed(1)
}

// 获取进度条颜色
const getProgressColor = (stock: number, total: number) => {
  if (total === 0) return '#909399'
  const percentage = (stock / total) * 100
  if (percentage > 50) return '#67c23a'
  if (percentage > 20) return '#e6a23c'
  return '#f56c6c'
}

// 格式化时间
const formatDateTime = (time: string) => {
  return new Date(time).toLocaleString('zh-CN', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
  })
}

// 格式化剩余时间
const formatRemainingTime = () => {
  if (!seckill.value) return '00:00:00'
  const now = new Date().getTime()
  const end = new Date(seckill.value.endTime).getTime()
  const diff = Math.max(0, end - now)

  const hours = Math.floor(diff / (1000 * 60 * 60))
  const minutes = Math.floor((diff % (1000 * 60 * 60)) / (1000 * 60))
  const seconds = Math.floor((diff % (1000 * 60)) / 1000)

  return `${hours.toString().padStart(2, '0')}:${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}`
}

// 格式化倒计时
const formatCountdown = () => {
  if (!seckill.value) return '00:00:00'
  const now = new Date().getTime()
  const start = new Date(seckill.value.startTime).getTime()
  const diff = Math.max(0, start - now)

  const days = Math.floor(diff / (1000 * 60 * 60 * 24))
  const hours = Math.floor((diff % (1000 * 60 * 60 * 24)) / (1000 * 60 * 60))
  const minutes = Math.floor((diff % (1000 * 60 * 60)) / (1000 * 60))
  const seconds = Math.floor((diff % (1000 * 60)) / 1000)

  if (days > 0) {
    return `${days}天 ${hours}小时 ${minutes}分 ${seconds}秒`
  }
  return `${hours.toString().padStart(2, '0')}:${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}`
}

// 对话框标题
const resultDialogTitle = computed(() => {
  return seckillResult.value.success ? '🎉 秒杀成功' : '😔 秒杀失败'
})

// 导航
const goBack = () => {
  router.push('/seckill')
}

// 生命周期
onMounted(() => {
  fetchSeckillDetail()
  countdownInterval = setInterval(() => {
    // 强制更新倒计时
  }, 1000)
})

onUnmounted(() => {
  if (countdownInterval) {
    clearInterval(countdownInterval)
  }
})
</script>

<style scoped>
/* 样式保持不变，此处省略以节省篇幅，请使用原有样式 */
.seckill-detail-container {
  max-width: 1000px;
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

.seckill-main {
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
  width: 260px;
  height: 360px;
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

.seckill-info-section {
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

.price-section {
  display: flex;
  gap: 40px;
  margin-bottom: 24px;
  padding: 20px;
  background: #fff5f5;
  border-radius: 8px;
}

.original-price .price-label,
.seckill-price .price-label {
  display: block;
  font-size: 14px;
  color: #909399;
  margin-bottom: 8px;
}

.original-price .price-value {
  font-size: 24px;
  color: #909399;
  text-decoration: line-through;
}

.seckill-price .price-value {
  font-size: 36px;
  color: #f56c6c;
  font-weight: 700;
}

.discount-tag {
  display: inline-block;
  margin-left: 8px;
  padding: 2px 8px;
  background: #f56c6c;
  color: white;
  border-radius: 4px;
  font-size: 14px;
  vertical-align: super;
}

.status-section {
  margin-bottom: 24px;
}

.countdown-timer {
  margin-top: 12px;
}

.countdown-label {
  font-size: 14px;
  color: #909399;
}

.countdown-value {
  font-size: 24px;
  font-weight: 700;
  color: #f56c6c;
  font-family: monospace;
}

.stock-section {
  margin-bottom: 24px;
}

.stock-info {
  display: flex;
  justify-content: space-between;
  margin-bottom: 8px;
}

.stock-label {
  color: #909399;
}

.stock-value {
  font-weight: 600;
  color: #303133;
}

.time-section {
  display: flex;
  gap: 24px;
  margin-bottom: 24px;
}

.time-item {
  display: flex;
  align-items: center;
  gap: 8px;
  color: #606266;
  font-size: 14px;
}

.limit-section {
  margin-bottom: 24px;
}

.action-section {
  margin-top: 30px;
}

.seckill-btn {
  width: 100%;
  height: 56px;
  font-size: 20px;
  letter-spacing: 2px;
}

.book-detail-section,
.rules-section {
  margin-bottom: 30px;
}

.detail-card p,
.rules-list li {
  color: #606266;
  line-height: 1.8;
}

.rules-list {
  padding-left: 20px;
}

.rules-list li {
  margin-bottom: 8px;
}

.result-content {
  text-align: center;
  padding: 20px;
}

.result-icon {
  font-size: 64px;
  margin-bottom: 16px;
}

.result-content h3 {
  font-size: 24px;
  margin-bottom: 12px;
}

.result-content p {
  color: #606266;
}

.result-info {
  margin-top: 20px;
  padding: 16px;
  background: #f5f7fa;
  border-radius: 8px;
}

.result-info p {
  margin-bottom: 8px;
}

@media (max-width: 768px) {
  .seckill-main {
    flex-direction: column;
    align-items: center;
    text-align: center;
  }

  .book-cover {
    width: 200px;
    height: 280px;
  }

  .price-section {
    justify-content: center;
  }

  .time-section {
    justify-content: center;
    flex-wrap: wrap;
  }
}
</style>