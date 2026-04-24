import request from '../index'

// 搜索请求参数
export interface SearchRequest {
  keyword: string
  type?: 'all' | 'book' | 'post' | 'user'
  page?: number
  size?: number
  sortBy?: string
  sortOrder?: 'asc' | 'desc'
}

// 搜索结果
export interface SearchResult<T> {
  total: number
  items: T[]
  took: number
  keyword: string
  suggestions?: string[]
  aggregations?: Record<string, any>
}

// 搜索API
export const searchApi = {
  // 全局搜索
  globalSearch: (data: SearchRequest) => {
    return request.post('/search/global', data)
  },
  
  // 快速搜索
  quickSearch: (params: { 
    keyword: string; 
    type?: string; 
    page?: number; 
    size?: number 
  }) => {
    return request.get('/search/quick', { params })
  },
  
  // 搜索建议
  searchSuggest: (prefix: string) => {
    return request.get('/search/suggest', { params: { prefix } })
  },
  
  // 搜索聚合
  searchAggregation: (data: SearchRequest) => {
    return request.post('/search/aggregation', data)
  },
  
  // 高级搜索
  advancedSearch: (data: {
    keyword?: string
    author?: string
    tags?: string[]
    minDate?: string
    maxDate?: string
    page?: number
    size?: number
  }) => {
    return request.post('/search/advanced', data)
  }
}