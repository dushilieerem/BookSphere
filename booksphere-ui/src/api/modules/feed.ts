import request from '../index'

// Feed流接口
export interface FeedItem {
  id: number
  postId: number
  userId: number
  timestamp: number
  createdAt: string
  isRead: boolean
  type: 'post' | 'like' | 'comment' | 'follow'
  post?: any // 关联的Post信息
  user?: any // 关联的User信息
  comment?: any // 关联的评论信息
  targetUser?: any // 关联的目标用户信息
}

// Feed流API
export const feedApi = {
  // 获取Feed流
  getFeed: (params: { page?: number; size?: number }) => {
    return request.get('/feed/list', { params })
  },
  
  // 获取推荐Feed流
  getRecommendFeed: (params: { page?: number; size?: number }) => {
    return request.get('/feed/recommend', { params })
  },
  
  // 获取热门Feed流
  getHotFeed: (params: { page?: number; size?: number }) => {
    return request.get('/feed/hot', { params })
  },
  
  // 刷新Feed流
  refreshFeed: () => {
    return request.post('/feed/refresh')
  },
  
  // 标记已读
  markAsRead: (feedId: number) => {
    return request.post(`/feed/${feedId}/read`)
  },
  
  // 批量标记已读
  batchMarkAsRead: (feedIds: number[]) => {
    return request.post('/feed/batch-read', { feedIds })
  }
}