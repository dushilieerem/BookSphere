import request from '../index'

// 点赞API
export const likeApi = {
  // 点赞
  like: (postId: number) => {
    return request.post(`/like/${postId}`)
  },
  
  // 取消点赞
  unlike: (postId: number) => {
    return request.delete(`/like/${postId}`)
  },
  
  // 获取点赞状态
  getLikeStatus: (postId: number) => {
    return request.get(`/like/${postId}/status`)
  },
  
  // 获取点赞列表
  getLikesByPost: (postId: number, params: { page?: number; size?: number }) => {
    return request.get(`/like/post/${postId}`, { params })
  },
  
  // 获取用户的点赞列表
  getUserLikes: (userId: number, params: { page?: number; size?: number }) => {
    return request.get(`/like/user/${userId}`, { params })
  }
}