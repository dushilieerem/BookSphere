import request from '../index'

// 流式聊天请求接口
export interface StreamingRequest {
  query: string
  bookId?: number
  options?: {
    temperature?: number
    maxTokens?: number
    contextWindow?: number
    enableSpoilerCheck?: boolean
  }
}

// 流式响应块接口
export interface StreamingResponse {
  responseId: string
  content: string
  final: boolean
  traceId: string
  timestamp: string
  citations?: Record<string, any>
  spoilerWarning?: boolean
  error?: boolean
  metadata?: Record<string, any>
}

// Trace信息接口
export interface AgentTrace {
  traceId: string
  userId: string
  bookId: string
  operation: string
  startTime: string
  endTime?: string
  success: boolean
  message: string
  metadata: Record<string, any>
  steps: Array<{
    name: string
    startTime: string
    endTime: string
    duration: number
    success: boolean
    input?: any
    output?: any
  }>
}

// 性能指标接口
export interface PerformanceMetrics {
  avgResponseTime: number
  p95ResponseTime: number
  p99ResponseTime: number
  totalRequests: number
  successRate: number
  avgTokensPerRequest: number
}

// Reading Partner API
export const readingPartnerApi = {
  // 流式聊天接口 - 使用SSE
  streamChat: (data: StreamingRequest): EventSource => {
    const params = new URLSearchParams()
    params.append('query', data.query)
    if (data.bookId) params.append('bookId', data.bookId.toString())
    if (data.options) params.append('options', JSON.stringify(data.options))
    
    return new EventSource(`/api/reading-partner/stream-chat?${params.toString()}`)
  },
  
  // 健康检查
  healthCheck: () => {
    return request.get('/reading-partner/health')
  },
  
  // 获取Trace信息
  getTrace: (traceId: string) => {
    return request.get(`/reading-partner/trace/${traceId}`)
  },
  
  // 搜索Traces
  searchTraces: (params?: {
    userId?: number
    bookId?: number
    operation?: string
    from?: number
    to?: number
  }) => {
    return request.get('/reading-partner/traces', { params })
  }
}