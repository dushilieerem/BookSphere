<template>
  <div class="seckill-container">
    <!-- 页面头部 -->
    <div class="page-header">
      <h1 class="page-title">⚡ 限时秒杀</h1>
      <p class="page-subtitle">抢购热门电子书，享受超值优惠</p>
    </div>

    <!-- 秒杀倒计时 -->
    <div class="countdown-section">
      <div class="countdown-card">
        <div class="countdown-header">
          <h3>🕒 下一场秒杀倒计时</h3>
          <el-tag type="danger" size="large">即将开始</el-tag>
        </div>

        <div class="countdown-timer">
          <div class="time-unit">
            <span class="time-value">{{ countdown.hours }}</span>
            <span class="time-label">小时</span>
          </div>
          <div class="time-separator">:</div>
          <div class="time-unit">
            <span class="time-value">{{ countdown.minutes }}</span>
            <span class="time-label">分钟</span>
          </div>
          <div class="time-separator">:</div>
          <div class="time-unit">
            <span class="time-value">{{ countdown.seconds }}</span>
            <span class="time-label">秒</span>
          </div>
        </div>

        <div class="countdown-tip">
          <el-icon><InfoFilled /></el-icon>
          <span>提前准备好，秒杀开始后立即抢购！</span>
        </div>
      </div>
    </div>

    <!-- 秒杀活动列表 -->
    <div class="seckill-list-section">
      <div class="section-header">
        <h2>🔥 正在进行</h2>
        <div class="section-tabs">
          <el-radio-group v-model="activeTab" @change="handleTabChange">
            <el-radio-button label="ongoing">进行中</el-radio-button>
            <el-radio-button label="upcoming">即将开始</el-radio-button>
            <el-radio-button label="ended">已结束</el-radio-button>
          </el-radio-group>
        </div>
      </div>

      <div class="seckill-list">
        <div v-if="loading" class="loading-container">
          <el-skeleton :rows="4" animated />
        </div>

        <div v-else-if="filteredSeckills.length === 0" class="empty-state">
          <div class="empty-icon">⏰</div>
          <h3>暂无秒杀活动</h3>
          <p>当前没有进行中的秒杀活动，请关注后续活动</p>
        </div>

        <div v-else class="seckill-grid">
          <div
            v-for="seckill in paginatedSeckills"
            :key="seckill.id"
            class="seckill-card"
            :class="{ 'sold-out': seckill.stock === 0 }"
          >
            <div class="seckill-badge">
              <el-tag v-if="seckill.stock === 0" type="danger" size="small">已售罄</el-tag>
              <el-tag v-else type="success" size="small">限时秒杀</el-tag>
            </div>

            <div class="seckill-content">
              <!-- 书籍封面 -->
              <div class="book-cover" @click="openSeckillDetail(seckill.id)">
                <img v-if="seckill.bookCover" :src="seckill.bookCover" :alt="seckill.bookTitle">
                <div v-else class="book-cover-placeholder">
                  <span class="cover-text">{{ seckill.bookTitle?.charAt(0) }}</span>
                </div>
              </div>

              <!-- 书籍信息 -->
              <div class="book-info">
                <h3 class="book-title" @click="openSeckillDetail(seckill.id)">
                  {{ seckill.bookTitle }}
                </h3>
                <p class="book-author">{{ seckill.bookAuthor }}</p>

                <!-- 价格信息 -->
                <div class="price-info">
                  <div class="original-price">
                    <span class="price-label">原价：</span>
                    <span class="price-value">¥{{ seckill.originalPrice }}</span>
                  </div>
                  <div class="seckill-price">
                    <span class="price-label">秒杀价：</span>
                    <span class="price-value">¥{{ seckill.seckillPrice }}</span>
                    <span class="discount-tag">
                      {{ calculateDiscount(seckill.originalPrice, seckill.seckillPrice) }}折
                    </span>
                  </div>
                </div>

                <!-- 库存信息 -->
                <div class="stock-info">
                  <div class="stock-progress">
                    <div class="progress-text">
                      <span>剩余库存：{{ seckill.stock }} / {{ seckill.totalStock }}</span>
                      <span>{{ Math.round((seckill.stock / seckill.totalStock) * 100) }}%</span>
                    </div>
                    <el-progress
                      :percentage="Math.round((seckill.stock / seckill.totalStock) * 100)"
                      :color="getProgressColor(seckill.stock, seckill.totalStock)"
                      :show-text="false"
                    />
                  </div>
                </div>

                <!-- 时间信息 -->
                <div class="time-info">
                  <div class="time-item">
                    <el-icon><Clock /></el-icon>
                    <span>开始：{{ formatTime(seckill.startTime) }}</span>
                  </div>
                  <div class="time-item">
                    <el-icon><Clock /></el-icon>
                    <span>结束：{{ formatTime(seckill.endTime) }}</span>
                  </div>
                </div>

                <!-- 操作按钮 -->
                <div class="action-buttons">
                  <el-button
                    v-if="seckill.status === 1 && seckill.stock > 0"
                    type="danger"
                    size="large"
                    class="seckill-btn"
                    :loading="seckill.loading"
                    :disabled="seckill.hasPurchased"
                    @click="handleSeckill(seckill)"
                  >
                    {{ seckill.hasPurchased ? '已抢购' : '立即抢购' }}
                  </el-button>

                  <el-button
                    v-else-if="seckill.status === 0"
                    type="info"
                    size="large"
                    class="seckill-btn"
                    disabled
                  >
                    即将开始
                  </el-button>

                  <el-button
                    v-else
                    type="info"
                    size="large"
                    class="seckill-btn"
                    disabled
                  >
                    已结束
                  </el-button>

                  <el-button
                    type="primary"
                    size="large"
                    plain
                    @click="openSeckillDetail(seckill.id)"
                  >
                    查看详情
                  </el-button>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- 分页 -->
      <div v-if="filteredSeckills.length > 0" class="pagination-container">
        <el-pagination
          v-model:current-page="currentPage"
          v-model:page-size="pageSize"
          :page-sizes="[8, 16, 24, 32]"
          layout="total, sizes, prev, pager, next, jumper"
          :total="filteredSeckills.length"
          @size-change="handleSizeChange"
          @current-change="handleCurrentChange"
        />
      </div>
    </div>

    <!-- 秒杀规则 -->
    <div class="rules-section">
      <el-card class="rules-card">
        <template #header>
          <div class="card-header">
            <h3>📋 秒杀规则</h3>
          </div>
        </template>

        <div class="rules-content">
          <div class="rule-item">
            <div class="rule-icon">1</div>
            <div class="rule-text">
              <h4>每人限购</h4>
              <p>每个秒杀活动每位用户限购1件，防止恶意抢购</p>
            </div>
          </div>

          <div class="rule-item">
            <div class="rule-icon">2</div>
            <div class="rule-text">
              <h4>库存真实</h4>
              <p>所有秒杀商品库存真实有效，售完即止</p>
            </div>
          </div>

          <div class="rule-item">
            <div class="rule-icon">3</div>
            <div class="rule-text">
              <h4>公平公正</h4>
              <p>采用先进的高并发架构，确保秒杀公平性</p>
            </div>
          </div>

          <div class="rule-item">
            <div class="rule-icon">4</div>
            <div class="rule-text">
              <h4>快速响应</h4>
              <p>秒杀结果实时反馈，订单自动处理</p>
            </div>
          </div>
        </div>
      </el-card>
    </div>

    <!-- 秒杀结果对话框 -->
    <el-dialog
      v-model="showResultDialog"
      :title="resultDialogTitle"
      width="500px"
      :before-close="handleResultDialogClose"
    >
      <div class="result-dialog-content">
        <div v-if="seckillResult.success" class="success-result">
          <div class="result-icon">🎉</div>
          <h3>恭喜！抢购成功</h3>
          <p>您已成功抢购《{{ seckillResult.bookTitle }}》</p>

          <div class="order-info">
            <div class="info-item">
              <span class="info-label">订单号：</span>
              <span class="info-value">{{ seckillResult.orderNo }}</span>
            </div>
            <div class="info-item">
              <span class="info-label">秒杀价格：</span>
              <span class="info-value">¥{{ seckillResult.price }}</span>
            </div>
            <div class="info-item">
              <span class="info-label">订单状态：</span>
              <el-tag type="success" size="small">待支付</el-tag>
            </div>
          </div>

          <div class="action-buttons">
            <el-button type="primary" @click="goToOrder(seckillResult.orderNo)">
              查看订单
            </el-button>
            <el-button @click="showResultDialog = false">继续秒杀</el-button>
          </div>
        </div>

        <div v-else class="failed-result">
          <div class="result-icon">😔</div>
          <h3>抢购失败</h3>
          <p>{{ seckillResult.message }}</p>

          <div class="failure-reason">
            <el-alert
              :title="getFailureReason(seckillResult.reason)"
              type="warning"
              :closable="false"
            />
          </div>

          <div class="action-buttons">
            <el-button type="primary" @click="showResultDialog = false">
              继续秒杀
            </el-button>
          </div>
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { InfoFilled, Clock } from '@element-plus/icons-vue'
// 假设您的 API 模块类型导出如下，请根据实际情况调整
import { seckillApi, type SeckillActivity as BaseSeckillActivity, type SeckillResponse } from '../api/modules/seckill'

// ========== 扩展类型定义 ==========
interface SeckillActivity extends BaseSeckillActivity {
  bookAuthor?: string          // 作者名（API 可能未返回，设为可选）
  totalStock: number           // 总库存（前端计算/模拟）
  loading: boolean             // 按钮加载状态
  hasPurchased: boolean        // 当前用户是否已抢购
}

// 扩展结果类型，添加 price 字段
interface ExtendedSeckillResult extends SeckillResponse {
  bookTitle?: string
  reason?: string
  price?: number
}

const router = useRouter()

// ========== 状态 ==========
const loading = ref(false)
const activeTab = ref('ongoing')
const seckills = ref<SeckillActivity[]>([])
const countdown = ref({ hours: '00', minutes: '00', seconds: '00' })
let countdownInterval: ReturnType<typeof setInterval> | null = null

// 分页状态
const currentPage = ref(1)
const pageSize = ref(8)

// 对话框状态
const showResultDialog = ref(false)
const seckillResult = ref<ExtendedSeckillResult>({
  success: false,
  orderNo: '',
  message: '',
  seckillId: 0,
  userId: 0,
  bookTitle: '',
  reason: '',
  price: 0
})

// ========== 方法 ==========
// 获取秒杀活动列表
const fetchSeckills = async () => {
  loading.value = true
  try {
    const response = await seckillApi.getSeckillList()
    // 根据您的 API 封装，可能返回的是 AxiosResponse，需要取 data 字段
    // 这里假设 API 模块已直接返回数据数组，如果不是，请使用 response.data
    const data = (response as any).data ? (response as any).data : response

    seckills.value = data.map((seckill: BaseSeckillActivity) => ({
      ...seckill,
      bookAuthor: (seckill as any).bookAuthor || '未知作者', // 若 API 无此字段，给出默认值
      loading: false,
      hasPurchased: false,
      totalStock: seckill.stock + 50 // 模拟总库存，实际应从 API 获取
    }))
  } catch (error) {
    console.error('获取秒杀活动失败:', error)
    ElMessage.error('获取秒杀活动失败')
  } finally {
    loading.value = false
  }
}

// 过滤秒杀活动
const filteredSeckills = computed(() => {
  const now = new Date().getTime()
  return seckills.value.filter(seckill => {
    const startTime = new Date(seckill.startTime).getTime()
    const endTime = new Date(seckill.endTime).getTime()

    switch (activeTab.value) {
      case 'ongoing':
        return now >= startTime && now <= endTime
      case 'upcoming':
        return now < startTime
      case 'ended':
        return now > endTime
      default:
        return true
    }
  })
})

// 分页数据
const paginatedSeckills = computed(() => {
  const start = (currentPage.value - 1) * pageSize.value
  const end = start + pageSize.value
  return filteredSeckills.value.slice(start, end)
})

// 处理秒杀
const handleSeckill = async (seckill: SeckillActivity) => {
  try {
    // 获取秒杀路径
    const pathResponse = await seckillApi.getSeckillPath(seckill.id)
    // 根据 API 封装情况取 data
    const path = (pathResponse as any).data ?? pathResponse

    // 执行秒杀
    seckill.loading = true
    const resultResponse = await seckillApi.executeSeckill({
      seckillId: seckill.id,
      path: path
    })
    const result = (resultResponse as any).data ?? resultResponse

    seckillResult.value = {
      ...result,
      bookTitle: seckill.bookTitle,
      price: seckill.seckillPrice,
      reason: (result as any).reason
    }

    showResultDialog.value = true

    // 更新库存
    if (result.success) {
      seckill.stock--
      seckill.hasPurchased = true
    }
  } catch (error: any) {
    console.error('秒杀失败:', error)

    seckillResult.value = {
      success: false,
      orderNo: '',
      message: error.message || '秒杀失败',
      seckillId: seckill.id,
      userId: 0,
      bookTitle: seckill.bookTitle,
      reason: error.code || 'unknown',
      price: seckill.seckillPrice
    }

    showResultDialog.value = true
  } finally {
    seckill.loading = false
  }
}

// 打开秒杀详情
const openSeckillDetail = (id: number) => {
  router.push(`/seckill/${id}`)
}

// 查看订单
const goToOrder = (orderNo: string) => {
  // 提示开发中，参数使用避免未使用警告
  ElMessage.info(`订单功能开发中... 订单号：${orderNo}`)
  showResultDialog.value = false
}

// 计算折扣
const calculateDiscount = (original: number, seckill: number) => {
  return ((seckill / original) * 10).toFixed(1)
}

// 获取进度条颜色
const getProgressColor = (stock: number, total: number) => {
  const percentage = (stock / total) * 100
  if (percentage > 50) return '#67c23a'
  if (percentage > 20) return '#e6a23c'
  return '#f56c6c'
}

// 获取失败原因
const getFailureReason = (reason?: string) => {
  switch (reason) {
    case 'sold_out':
      return '商品已售罄'
    case 'already_purchased':
      return '您已经购买过该商品'
    case 'not_started':
      return '活动尚未开始'
    case 'ended':
      return '活动已结束'
    default:
      return '系统繁忙，请稍后重试'
  }
}

// 格式化时间
const formatTime = (time: string) => {
  const date = new Date(time)
  return date.toLocaleString('zh-CN', {
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit'
  })
}

// 更新倒计时
const updateCountdown = () => {
  const targetTime = new Date()
  targetTime.setHours(targetTime.getHours() + 1)

  const now = new Date().getTime()
  const target = targetTime.getTime()
  const diff = Math.max(0, target - now)

  const hours = Math.floor(diff / (1000 * 60 * 60))
  const minutes = Math.floor((diff % (1000 * 60 * 60)) / (1000 * 60))
  const seconds = Math.floor((diff % (1000 * 60)) / 1000)

  countdown.value = {
    hours: hours.toString().padStart(2, '0'),
    minutes: minutes.toString().padStart(2, '0'),
    seconds: seconds.toString().padStart(2, '0')
  }
}

// 标签切换
const handleTabChange = () => {
  currentPage.value = 1
}

// 分页处理
const handleSizeChange = (size: number) => {
  pageSize.value = size
  currentPage.value = 1
}

const handleCurrentChange = (page: number) => {
  currentPage.value = page
}

// 对话框关闭处理
const handleResultDialogClose = (done: () => void) => {
  if (seckillResult.value.success) {
    ElMessageBox.confirm('确定要关闭吗？订单信息将不再显示。', '提示', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    }).then(() => {
      done()
    }).catch(() => {
      // 取消关闭
    })
  } else {
    done()
  }
}

// 计算对话框标题
const resultDialogTitle = computed(() => {
  return seckillResult.value.success ? '🎉 秒杀成功' : '😔 秒杀失败'
})

// ========== 生命周期 ==========
onMounted(() => {
  fetchSeckills()
  updateCountdown()
  countdownInterval = setInterval(updateCountdown, 1000)
})

onUnmounted(() => {
  if (countdownInterval) {
    clearInterval(countdownInterval)
    countdownInterval = null
  }
})
</script>

<style scoped>
/* 样式保持不变，此处省略以节省篇幅，请使用原有样式 */
</style>