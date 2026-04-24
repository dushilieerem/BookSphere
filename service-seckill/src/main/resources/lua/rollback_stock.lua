-- =============================================
-- 库存回滚 Lua 脚本
-- 用于订单取消或支付超时
-- =============================================

-- 参数说明：
-- KEYS[1]: 库存key (seckill:stock:{seckillId})
-- KEYS[2]: 用户购买记录key (seckill:user:{seckillId})
-- ARGV[1]: 用户ID
-- ARGV[2]: 订单号

-- 返回值：
-- 1: 成功
-- 0: 用户未购买，无需回滚
-- -1: 库存key不存在
-- -2: 系统异常

-- 1. 检查库存key是否存在
local stockKey = KEYS[1]
local userKey = KEYS[2]
local userId = ARGV[1]
local orderNo = ARGV[2]

local stockExists = redis.call('EXISTS', stockKey)
if stockExists == 0 then
    -- 库存key不存在，可能活动已结束
    return -1
end

-- 2. 检查用户是否在购买记录中
local isMember = redis.call('SISMEMBER', userKey, userId)
if isMember == 0 then
    -- 用户不在购买记录中，无需回滚
    return 0
end

-- 3. 从用户购买记录中移除
redis.call('SREM', userKey, userId)

-- 4. 增加库存（回滚）
redis.call('INCR', stockKey)

-- 5. 删除订单临时记录
local orderKey = "seckill:order:" .. orderNo
redis.call('DEL', orderKey)

-- 6. 记录回滚日志（可选）
local rollbackLogKey = "seckill:rollback:log"
local logData = string.format("%s|%s|%s|%d", 
    orderNo, userId, stockKey, redis.call('TIME')[1])
redis.call('LPUSH', rollbackLogKey, logData)
redis.call('LTRIM', rollbackLogKey, 0, 999) -- 只保留最近1000条

return 1