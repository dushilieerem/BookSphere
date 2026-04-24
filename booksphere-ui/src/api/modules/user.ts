import request from '../index'

// 用户注册接口
export interface RegisterParams {
  username: string
  password: string
  email?: string
  nickname?: string
}

// 用户登录接口
export interface LoginParams {
  username: string
  password: string
}

// 用户信息接口
export interface UserInfo {
  id: number
  username: string
  nickname: string
  email: string
  avatar: string
  bio: string
  createdAt: string
  updatedAt: string
}

// 登录返回接口
export interface LoginResult {
  token: string
  userInfo: UserInfo
}

// 用户API
export const userApi = {
  // 用户注册
  register: (data: RegisterParams) => {
    return request.post('/user/register', data)
  },
  
  // 用户登录
  login: (data: LoginParams) => {
    return request.post('/user/login', data)
  },
  
  // 获取用户信息
  getProfile: () => {
    return request.get('/user/profile')
  },
  
  // 更新用户信息
  updateProfile: (data: Partial<UserInfo>) => {
    return request.put('/user/profile', data)
  },
  
  // 修改密码
  changePassword: (oldPassword: string, newPassword: string) => {
    return request.put('/user/password', { oldPassword, newPassword })
  },
  
  // 上传头像
  uploadAvatar: (formData: FormData) => {
    return request.post('/user/avatar', formData, {
      headers: {
        'Content-Type': 'multipart/form-data'
      }
    })
  },

  // 根据ID获取用户信息
  getUserById: (userId: number) => {
    return request.get(`/user/${userId}`)
  }
}
