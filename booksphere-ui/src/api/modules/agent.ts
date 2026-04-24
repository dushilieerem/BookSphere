import request from '../index'

// 聊天请求接口
export interface ChatRequest {
  message: string
  bookId?: number
  options?: {
    temperature?: number
    maxTokens?: number
    contextWindow?: number
  }
}

// 聊天响应接口
export interface ChatResponse {
  responseId: string
  content: string
  citations?: Array<{
    page: number
    text: string
    confidence: number
  }>
  traceId: string
  timestamp: string
  metadata?: Record<string, any>
}

// 聊天历史接口
export interface ChatHistory {
  id: number
  userId: number
  bookId?: number
  userMessage: string
  aiResponse: string
  citations?: string
  createdAt: string
  updatedAt: string
}

// Agent API
export const agentApi = {
  // 用户主动聊天接口
  chat: (data: ChatRequest) => {
    return request.post('/agent/chat', data)
  },
  
  // 获取聊天历史
  getChatHistory: () => {
    return request.get('/agent/history')
  },
  
  // 流式聊天接口（SSE）
  streamChat: (data: ChatRequest) => {
    return new EventSource(`/api/agent/chat/stream?message=${encodeURIComponent(data.message)}&bookId=${data.bookId || ''}`)
  }
}