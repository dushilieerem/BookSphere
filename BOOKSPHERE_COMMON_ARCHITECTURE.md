# BookSphere 通用模块架构

## 🎯 项目概述

BookSphere-Common 是 BookSphere 的通用模块库，为所有微服务提供共享的工具类、通用配置、基础框架等。采用 Maven 多模块结构，通过依赖继承实现代码复用和版本统一管理。

## ⚔️ 核心功能模块

### 战役一：统一工具库 ✅

**核心痛点解决**：各微服务工具类重复编写，代码不统一

**企业级方案**：

1. **工具类集中**：JwtUtils、DateUtils、StringUtils 等
2. **全局异常处理**：统一异常定义和返回格式
3. **日志统一**：MDC 链路追踪 ID
4. **配置中心化**：环境变量管理

**关键代码**：

- `JwtUtils.java` - JWT 工具类
- `DateUtils.java` - 日期工具
- `StringUtils.java` - 字符串工具
- `Result.java` - 统一响应 VO

### 战役二：ORM 框架集成 ✅

**核心痛点解决**：数据库操作重复代码多

**企业级方案**：

1. **MyBatis-Plus 封装**：BaseEntity、BaseMapper
2. **通用 CRUD**：无需手写 SQL
3. **性能优化**：自动分页、柔性事务
4. **多数据源支持**：读写分离、分库分表

**关键代码**：

- `BaseEntity.java` - 基础实体类
- `BaseMapper.java` - 通用 Mapper
- `MybatisPlusConfig.java` - 配置

### 战役三：缓存封装 ✅

**核心痛点解决**：Redis 操作繁琐，缺乏统一的缓存策略

**企业级方案**：

1. **缓存注解**：@Cacheable、@CacheEvict
2. **分布式锁**：Redis 实现的 Redisson
3. **缓存预热**：启动时加载热点数据
4. **缓存穿透保护**：BloomFilter

**关键代码**：

- `RedisTemplate` 配置
- `RedisLockUtil.java` - 分布式锁
- `CacheConfig.java` - 缓存配置

### 战役四：消息队列封装 ✅

**核心痛点解决**：RocketMQ 集成复杂，配置分散

**企业级方案**：

1. **Producer 封装**：统一的发送接口
2. **Consumer 模板**：重试、幂等性统一处理
3. **消息 VO**：统一的消息格式
4. **死信队列处理**：自动降级处理

**关键代码**：

- `RocketMQTemplate.java` - 模板类
- `MessageVO.java` - 消息基类
- `RocketMQConsumerTemplate.java` - 消费者模板

## 🏗️ 架构设计

### 1. 通用模块结构

```
booksphere-common/
├── src/main/java/com/booksphere/
│   ├── common/
│   │   ├── config/           # 通用配置类
│   │   │   ├── MybatisPlusConfig.java
│   │   │   ├── CacheConfig.java
│   │   │   ├── RocketMQConfig.java
│   │   │   └── WebSocketConfig.java
│   │   ├── exception/         # 异常定义
│   │   │   ├── BizException.java
│   │   │   ├── SystemException.java
│   │   │   └── GlobalExceptionHandler.java
│   │   ├── result/            # 统一响应
│   │   │   ├── Result.java
│   │   │   ├── PageResult.java
│   │   │   └── ResultCode.java
│   │   ├── util/              # 工具类
│   │   │   ├── JwtUtils.java
│   │   │   ├── DateUtils.java
│   │   │   ├── StringUtils.java
│   │   │   ├── RedisLockUtil.java
│   │   │   ├── IdUtils.java (雪花 ID)
│   │   │   └── DigestUtils.java
│   │   ├── entity/            # 基础实体
│   │   │   ├── BaseEntity.java
│   │   │   └── BaseUser.java
│   │   ├── mapper/            # 通用 Mapper
│   │   │   └── BaseMapper.java
│   │   ├── context/           # 上下文
│   │   │   ├── UserContext.java (当前用户信息)
│   │   │   └── RequestContext.java (请求上下文)
│   │   ├── interceptor/       # 拦截器
│   │   │   └── LogInterceptor.java (日志记录)
│   │   ├── filter/            # 过滤器
│   │   │   └── MDCFilter.java (链路追踪)
│   │   ├── mq/                # 消息队列
│   │   │   ├── MessageVO.java
│   │   │   ├── ProducerTemplate.java
│   │   │   └── ConsumerTemplate.java
│   │   └── constant/          # 常量定义
│   │       ├── RedisKeyConstant.java
│   │       ├── CacheConstant.java
│   │       └── MqConstant.java
│   └── entity/                # 通用实体类
│       ├── User.java
│       ├── Book.java
│       └── Page.java
└── pom.xml
```

### 2. 关键类说明

#### BaseEntity - 基础实体类

```java
@Data
public class BaseEntity {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;              // 雪花 ID

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableField(fill = FieldFill.INSERT)
    private Long createBy;        // 创建人 ID

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateBy;        // 修改人 ID

    @TableLogic
    private Integer isDeleted;    // 逻辑删除标志
}
```

#### Result - 统一响应

```java
@Data
public class Result<T> {
    private Integer code;           // 状态码
    private String message;         // 提示信息
    private T data;                 // 数据体
    private Long timestamp;         // 时间戳

    public static <T> Result<T> success(T data) {
        return new Result<>(200, "成功", data);
    }

    public static <T> Result<T> error(String message) {
        return new Result<>(500, message, null);
    }
}
```

#### JwtUtils - JWT 工具类

```java
public class JwtUtils {
    public static String createToken(Long userId, String username,
                                     String secret, long expiration) {
        // 使用 JJWT 库生成 Token
        // Payload: { userId, username, exp }
    }

    public static Claims verifyToken(String token, String secret) {
        // 验证 Token 签名和有效期
        // 返回 Claims（用户信息）
    }

    public static Long getUserId(String token, String secret) {
        // 从 Token 中提取 userId
    }
}
```

#### RedisLockUtil - 分布式锁

```java
public class RedisLockUtil {
    // 获取分布式锁
    public boolean tryLock(String key, String value, long timeout) {
        // 使用 SET NX EX 原子性获取锁
    }

    // 释放分布式锁
    public void unlock(String key, String value) {
        // 使用 Lua 脚本原子性释放锁，防止误删
    }

    // 获取锁（带重试）
    public boolean tryLockWithRetry(String key, String value,
                                    long timeout, long retryMs) {
        // 自动重试指定次数
    }
}
```

## 🚀 核心技术栈

- **Spring Boot 3.3.0** - 微服务框架
- **Spring Cloud** - 服务治理
- **MyBatis-Plus** - ORM 框架
- **Redis** - 缓存 & 锁
- **RocketMQ** - 消息队列
- **JJWT** - JWT 库
- **Redisson** - 分布式工具库

## 📊 模块使用指南

### 1. 快速开始

```xml
<!-- pom.xml -->
<dependency>
    <groupId>com.booksphere</groupId>
    <artifactId>booksphere-common</artifactId>
    <version>1.0-SNAPSHOT</version>
</dependency>
```

### 2. 使用 BaseEntity

```java
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_book")
public class Book extends BaseEntity {
    private String title;
    private String author;
    private String fileUrl;
    private Integer parseStatus;
    private String aiSummary;
}
```

### 3. 使用统一异常处理

```java
// 业务异常
throw new BizException("书籍不存在");

// 系统异常
throw new SystemException("系统维护中，请稍后");

// 全局异常处理
@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(BizException.class)
    public Result<String> handleBizException(BizException e) {
        return Result.error(e.getMessage());
    }
}
```

### 4. 使用分布式锁

```java
@Service
public class BookService {
    @Autowired
    private RedisLockUtil redisLockUtil;

    public void parseBook(Long bookId) {
        String lockKey = "book_parse:" + bookId;
        String lockValue = UUID.randomUUID().toString();

        // 获取锁
        if (!redisLockUtil.tryLock(lockKey, lockValue, 600)) {
            throw new BizException("书籍正在被解析，请稍后");
        }

        try {
            // 业务逻辑
            doParse(bookId);
        } finally {
            // 释放锁
            redisLockUtil.unlock(lockKey, lockValue);
        }
    }
}
```

## 🔧 关键配置

```yaml
# MyBatis-Plus
mybatis-plus:
  mapper-locations: classpath*:/mapper/**/*.xml
  type-aliases-package: com.booksphere.entity
  configuration:
    log-impl: org.apache.ibatis.logging.slf4j.Slf4jImpl
  global-config:
    db-config:
      id-type: ASSIGN_ID # 雪花 ID
      table-underline: true

# Redis
spring:
  redis:
    host: localhost
    port: 6379
    timeout: 3000ms
    lettuce:
      pool:
        max-active: 20
        max-idle: 10
```

---

**最后更新**: 2026年4月  
**版本**: 1.0.0
