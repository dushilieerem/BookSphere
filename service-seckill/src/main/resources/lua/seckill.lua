-- =============================================
-- 秒杀库存扣减 Lua 脚本
-- 核心：原子操作，绝对防超卖
-- =============================================

-- 参数说明：
-- KEYS[1]: 库存key (seckill:stock:{seckillId})
-- KEYS[2]: 用户购买记录key (seckill:user:{seckillId})
-- ARGV[1]: 用户ID
-- ARGV[2]: 当前时间戳（毫秒）
-- ARGV[3]: 订单过期时间（秒）

-- 返回值：
-- 1: 成功
-- 0: 库存不足
-- -1: 重复购买
-- -2: 活动未开始或已结束
-- -3: 系统异常

-- 1. 检查库存是否存在（判断活动是否有效）
local stockKey = KEYS[1]
local userKey = KEYS[2]
local userId = ARGV[1]
local currentTime = tonumber(ARGV[2])
local expireSeconds = tonumber(ARGV[3])

-- 获取库存
local stock = redis.call('GET', stockKey)
if not stock then
    -- 库存key不存在，可能活动未开始或已结束
    return -2
end

stock = tonumber(stock)

-- 2. 检查用户是否已经购买过
local purchased = redis.call('SISMEMBER', userKey, userId)
if purchased == 1 then
    -- 用户已经购买过，防止重复购买
    return -1
end

-- 3. 检查库存是否充足
if stock <= 0 then
    -- 库存不足
    return 0
end

-- 4. 扣减库存（原子操作）
local newStock = redis.call('DECR', stockKey)
if newStock < 0 then
    -- 如果扣减后库存为负数，回滚（理论上不会发生，但安全起见）
    redis.call('INCR', stockKey)
    return 0
end

-- 5. 记录用户购买（防止重复购买）
redis.call('SADD', userKey, userId)

-- 6. 设置用户购买记录过期时间（与订单过期时间一致）
redis.call('EXPIRE', userKey, expireSeconds)

-- 7. 生成订单号（基于时间戳和用户ID）
local orderNo = string.format("SK%013d%06d", currentTime, userId % 1000000)

-- 8. 创建订单临时记录（15分钟后过期，用于支付验证）
local orderKey = "seckill:order:" .. orderNo
local orderData = {
    seckillId = string.match(stockKey, "%d+$"),
    userId = userId,
    stockKey = stockKey,
    userKey = userKey,
    createTime = currentTime
}

redis.call('HMSET', orderKey, 
    'seckillId', orderData.seckillId,
    'userId', orderData.userId,
    'stockKey', orderData.stockKey,
    'userKey', orderData.userKey,
    'createTime', orderData.createTime
)

-- 设置订单过期时间（15分钟）
redis.call('EXPIRE', orderKey, expireSeconds)

-- 9. 返回成功，包含订单号
return {1, orderNo}