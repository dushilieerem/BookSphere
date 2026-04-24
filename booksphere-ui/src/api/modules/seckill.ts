import request from '../index'

// 秒杀请求参数
export interface SeckillRequest {
  seckillId: number
  path: string
}

// 秒杀响应
export interface SeckillResponse {
  success: boolean
  orderNo: string
  message: string
  seckillId: number
  userId: number
}

// 秒杀活动
export interface SeckillActivity {
  id: number
  bookId: number
  bookTitle: string
  bookCover: string
  bookAuthor?: string
  originalPrice: number
  seckillPrice: number
  stock: number
  totalStock?: number
  startTime: string
  endTime: string
  status: number // 0:未开始 1:进行中 2:已结束
  limitPerUser: number
}

// 秒杀订单
export interface SeckillOrder {
  id: number
  orderNo: string
  seckillId: number
  userId: number
  status: number // 0:待支付 1:已支付 2:已取消 3:已完成
  price: number
  createdAt: string
  updatedAt: string
}

// 秒杀API
export const seckillApi = {
  // 获取秒杀路径
  getSeckillPath: (seckillId: number) => {
    return request.get(`/seckill/path/${seckillId}`)
  },
  
  // 执行秒杀
  executeSeckill: (data: SeckillRequest) => {
    return request.post('/seckill/execute', data)
  },
  
  // 查询秒杀结果
  getSeckillResult: (orderNo: string) => {
    return request.get(`/seckill/result/${orderNo}`)
  },
  
  // 获取秒杀活动列表
  getSeckillList: () => {
    return request.get('/seckill/list')
  },
  
  // 获取秒杀详情
  getSeckillDetail: (seckillId: number) => {
    return request.get(`/seckill/detail/${seckillId}`)
  },
  
  // 获取用户秒杀订单
  getUserSeckillOrders: (params: { page?: number; size?: number }) => {
    return request.get('/seckill/orders', { params })
  },
  
  // 取消秒杀订单
  cancelSeckillOrder: (orderNo: string) => {
    return request.post(`/seckill/order/${orderNo}/cancel`)
  },
  
  // 支付秒杀订单
  paySeckillOrder: (orderNo: string) => {
    return request.post(`/seckill/order/${orderNo}/pay`)
  }
}