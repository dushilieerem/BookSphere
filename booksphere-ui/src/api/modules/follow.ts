import request from '../index'

// 关注API
export const followApi = {
  // 关注用户
  follow: (userId: number) => {
    return request.post(`/follow/${userId}`)
  },
  
  // 取消关注
  unfollow: (userId: number) => {
    return request.delete(`/follow/${userId}`)
  },
  
  // 获取关注状态
  getFollowStatus: (userId: number) => {
    return request.get(`/follow/${userId}/status`)
  },
  
  // 获取关注列表
  getFollowingList: (userId: number, params: { page?: number; size?: number }) => {
    return request.get(`/follow/${userId}/following`, { params })
  },
  
  // 获取粉丝列表
  getFollowerList: (userId: number, params: { page?: number; size?: number }) => {
    return request.get(`/follow/${userId}/followers`, { params })
  },
  
  // 获取关注数量
  getFollowCounts: (userId: number) => {
    return request.get(`/follow/${userId}/counts`)
  }
}