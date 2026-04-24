# BookMate 虚拟书友 Agent API 文档

## 📖 概述

本文档描述了 BookMate 虚拟书友 Agent 的 RESTful API 接口。BookMate 是一个基于事件驱动的主动式伴读智能体，提供智能聊天、记忆管理和个性化推荐等功能。

## 🔐 认证与授权

所有 API 请求都需要通过 JWT Token 认证。Token 由网关统一验证，并通过 Header 透传用户ID。

### 请求头
```
X-User-Id: <用户ID>          # 必填，由网关透传
Content-Type: application/json # 必填
```

## 📊 基础信息

### 服务地址
- **开发环境**: http://localhost:8086/agent-service
- **生产环境**: http://<your-domain>/agent-service

### 响应格式
所有响应都使用统一的 JSON 格式：

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {}
}
```

### 状态码
| 状态码 | 说明 |
|--------|------|
| 200 | 成功 |
| 400 | 参数错误 |
| 401 | 未授权 |
| 403 | 禁止访问 |
| 404 | 资源不存在 |
| 429 | 请求过多 |
| 500 | 服务器内部错误 |

## 📱 API 接口

### 1. 用户聊天接口

与 BookMate 虚拟书友进行对话。

**Endpoint**: `POST /agent/chat`

**请求头**:
```
X-User-Id: 1001
Content-Type: application/json
```

**请求体**:
```json
{
  "message": "你好，最近有什么好书推荐吗？",
  "bookId": 1,
  "sessionId": "session-001"
}
```

**参数说明**:
| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| message | string | 是 | 用户消息内容 |
| bookId | long | 否 | 关联的书籍ID |
| sessionId | string | 否 | 会话ID，用于多轮对话 |

**响应体**:
```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "responseId": "resp-001",
    "content": "你好！根据你的阅读历史，我推荐《三体》系列。这是一部非常精彩的科幻小说，探讨了宇宙文明、黑暗森林法则等深刻主题。你对科幻题材感兴趣吗？",
    "responseTime": "2024-01-15T10:30:00",
    "hasToolCalls": false,
    "toolResults": null,
    "sessionId": "session-001"
  }
}
```

**响应字段说明**:
| 字段名 | 类型 | 说明 |
|--------|------|------|
| responseId | string | 响应ID |
| content | string | Agent回复内容 |
| responseTime | string | 响应时间 |
| hasToolCalls | boolean | 是否包含工具调用 |
| toolResults | object | 工具调用结果 |
| sessionId | string | 会话ID |

**错误响应**:
```json
{
  "code": 400,
  "msg": "消息内容不能为空",
  "data": null
}
```

### 2. 获取聊天历史

获取用户与 BookMate 的聊天历史记录。

**Endpoint**: `GET /agent/history`

**请求头**:
```
X-User-Id: 1001
```

**查询参数**:
| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| limit | int | 否 | 返回数量，默认10 |
| offset | int | 否 | 偏移量，默认0 |

**响应体**:
```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "short_term": [
      {
        "role": "user",
        "content": "你好，最近有什么好书推荐吗？",
        "timestamp": 1705300200000
      },
      {
        "role": "assistant",
        "content": "你好！根据你的阅读历史，我推荐《三体》系列...",
        "timestamp": 1705300210000
      }
    ],
    "long_term_count": 15,
    "user_profile": {
      "topics": [
        {
          "name": "科幻",
          "weight": 0.8,
          "last_updated": "2024-01-10T14:30:00"
        },
        {
          "name": "文学",
          "weight": 0.6,
          "last_updated": "2024-01-05T09:15:00"
        }
      ],
      "last_updated": "2024-01-15T10:30:00"
    }
  }
}
```

### 3. 清除聊天历史

清除用户的聊天历史记录。

**Endpoint**: `DELETE /agent/history`

**请求头**:
```
X-User-Id: 1001
```

**响应体**:
```json
{
  "code": 200,
  "msg": "聊天历史已清除",
  "data": null
}
```

### 4. 获取用户画像

获取用户的兴趣画像和阅读偏好。

**Endpoint**: `GET /agent/profile`

**请求头**:
```
X-User-Id: 1001
```

**响应体**:
```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "userId": 1001,
    "interests": [
      {
        "topic": "科幻",
        "confidence": 0.85,
        "last_engaged": "2024-01-14T20:30:00"
      },
      {
        "topic": "历史",
        "confidence": 0.65,
        "last_engaged": "2024-01-10T15:45:00"
      }
    ],
    "reading_stats": {
      "total_books": 12,
      "total_hours": 48.5,
      "favorite_genre": "科幻",
      "avg_reading_time": 25
    },
    "preferences": {
      "conversation_style": "深度探讨",
      "response_length": "中等",
      "humor_level": "适中"
    }
  }
}
```

### 5. 更新用户偏好

更新用户的对话偏好设置。

**Endpoint**: `PUT /agent/preferences`

**请求头**:
```
X-User-Id: 1001
Content-Type: application/json
```

**请求体**:
```json
{
  "conversationStyle": "简洁",
  "responseLength": "简短",
  "enableHumor": true
}
```

**响应体**:
```json
{
  "code": 200,
  "msg": "偏好设置已更新",
  "data": {
    "updated": true,
    "timestamp": "2024-01-15T10:35:00"
  }
}
```

## 🔄 WebSocket 接口

BookMate 支持 WebSocket 连接，用于实时消息推送。

### 连接地址
```
ws://localhost:8086/agent-service/ws/agent/{userId}
```

### 消息格式

#### 客户端发送:
```json
{
  "type": "CHAT",
  "content": "你好",
  "sessionId": "session-001",
  "timestamp": 1705300200000
}
```

#### 服务端推送:
```json
{
  "type": "ICE_BREAKER",  // 或 DISCUSSION_REPLY, SYSTEM_NOTIFICATION
  "content": "刚看完这本书呀！有什么感想吗？",
  "sender": "bookmate",
  "timestamp": 1705300210000,
  "metadata": {
    "bookId": 1,
    "suggestedTopics": ["科幻", "哲学"]
  }
}
```

### 消息类型
| 类型 | 说明 |
|------|------|
| ICE_BREAKER | 破冰搭讪消息 |
| DISCUSSION_REPLY | 深度讨论回复 |
| SYSTEM_NOTIFICATION | 系统通知 |
| READING_REMINDER | 阅读提醒 |
| ACTIVITY_NOTIFICATION | 活动通知 |

## 🚀 事件驱动接口

BookMate 通过 RocketMQ 接收业务事件，触发主动式伴读。

### 事件主题
```
booksphere-agent-events
```

### 事件格式
```json
{
  "eventType": "BOOK_STATUS_CHANGE",
  "userId": 1001,
  "bookId": 1,
  "eventTime": "2024-01-15T10:30:00",
  "data": {
    "oldStatus": "reading",
    "newStatus": "finished",
    "readingTime": 3600,
    "completionRate": 100
  }
}
```

### 支持的事件类型
| 事件类型 | 说明 | 触发动作 |
|----------|------|----------|
| BOOK_STATUS_CHANGE | 书籍状态变更 | 破冰搭讪 |
| USER_NIGHT_READING | 用户夜间阅读 | 关怀提醒 |
| USER_INTEREST_CHANGE | 用户兴趣变更 | 画像更新 |
| SYSTEM_SCHEDULED_TRIGGER | 系统定时触发 | 主动关怀 |

## 🧪 测试用例

### 测试脚本
```bash
#!/bin/bash

# 测试聊天接口
curl -X POST "http://localhost:8086/agent-service/agent/chat" \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 1001" \
  -d '{
    "message": "你好，最近有什么好书推荐吗？",
    "bookId": 1,
    "sessionId": "test-session-001"
  }'

# 测试获取历史
curl -X GET "http://localhost:8086/agent-service/agent/history" \
  -H "X-User-Id: 1001"

# 测试获取画像
curl -X GET "http://localhost:8086/agent-service/agent/profile" \
  -H "X-User-Id: 1001"
```

### 测试数据
```json
{
  "test_users": [
    {
      "userId": 1001,
      "name": "测试用户1",
      "interests": ["科幻", "历史"]
    },
    {
      "userId": 1002,
      "name": "测试用户2",
      "interests": ["文学", "哲学"]
    }
  ],
  "test_books": [
    {
      "bookId": 1,
      "title": "三体",
      "author": "刘慈欣",
      "genre": "科幻"
    },
    {
      "bookId": 2,
      "title": "活着",
      "author": "余华",
      "genre": "文学"
    }
  ]
}
```

## 🔧 错误处理

### 常见错误
| 错误码 | 错误信息 | 解决方案 |
|--------|----------|----------|
| 40001 | 消息内容过长 | 请缩短消息内容 |
| 40002 | 无效的书籍ID | 请检查书籍ID是否正确 |
| 40003 | 会话已过期 | 请创建新的会话 |
| 50001 | 系统繁忙 | 请稍后重试 |
| 50002 | AI服务不可用 | 请联系管理员 |

### 重试机制
对于 5xx 错误，建议采用指数退避策略重试：
1. 第一次重试：等待 1 秒
2. 第二次重试：等待 2 秒
3. 第三次重试：等待 4 秒
4. 后续不再重试

## 📈 性能指标

### 响应时间要求
| 接口 | P95响应时间 | 成功率 |
|------|-------------|--------|
| /agent/chat | < 3秒 | > 99% |
| /agent/history | < 1秒 | > 99.9% |
| /agent/profile | < 500ms | > 99.9% |

### 并发能力
- 单实例支持 1000 QPS
- 可水平扩展至 10000 QPS
- 连接池大小：1000

## 🔒 安全建议

1. **Token管理**: 定期更换 JWT Token
2. **频率限制**: 实施基于用户ID的限流策略
3. **输入验证**: 对所有输入进行严格验证
4. **输出过滤**: 对输出内容进行安全过滤
5. **日志脱敏**: 敏感信息不记录日志

## 📞 支持与反馈

如有问题或建议，请联系：
- **技术支持**: tech-support@booksphere.com
- **API问题**: api-issues@booksphere.com
- **紧急问题**: emergency@booksphere.com

---

**文档版本**: v1.0  
**最后更新**: 2024年  
**维护团队**: BookSphere 开发团队