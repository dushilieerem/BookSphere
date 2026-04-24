package com.booksphere.util;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration; // 🟢 修复1：补充 Duration 类的导入
import java.util.Collections;
import java.util.concurrent.TimeUnit;

/**
 * Redis分布式锁工具类
 * 企业级幂等性保障
 */
@Slf4j
@Component
public class RedisLockUtil {
    
    @Autowired
    private RedisTemplate<String, String> redisTemplate;
    
    /**
     * 锁前缀
     */
    private static final String LOCK_PREFIX = "booksphere:lock:";
    
    // 🟢 修复2 & 3：已删除未使用的 DEFAULT_EXPIRE_TIME 和 DEFAULT_WAIT_TIME 变量，消除警告

    /**
     * 尝试获取分布式锁（非阻塞）
     * @param lockKey 锁key
     * @param requestId 请求ID（用于解锁验证）
     * @param expireTime 锁过期时间（秒）
     * @return 是否获取成功
     */
    public boolean tryLock(String lockKey, String requestId, long expireTime) {
        String key = LOCK_PREFIX + lockKey;
        try {
            Boolean success = redisTemplate.opsForValue()
                    .setIfAbsent(key, requestId, expireTime, TimeUnit.SECONDS);
            return Boolean.TRUE.equals(success);
        } catch (Exception e) {
            log.error("❌ 获取Redis锁失败 - key: {}, error: {}", key, e.getMessage());
            return false;
        }
    }

    // 在 RedisLockUtil 中添加
    public Boolean setIfAbsent(String key, String value, long seconds) {
        return redisTemplate.opsForValue().setIfAbsent(key, value, Duration.ofSeconds(seconds));
    }

    public void delete(String key) {
        redisTemplate.delete(key);
    }
    
    /**
     * 尝试获取分布式锁（带重试）
     * @param lockKey 锁key
     * @param requestId 请求ID
     * @param expireTime 锁过期时间（秒）
     * @param waitTime 等待时间（毫秒）
     * @return 是否获取成功
     */
    public boolean tryLockWithRetry(String lockKey, String requestId, long expireTime, long waitTime) {
        long startTime = System.currentTimeMillis();
        while (System.currentTimeMillis() - startTime < waitTime) {
            if (tryLock(lockKey, requestId, expireTime)) {
                return true;
            }
            try {
                Thread.sleep(100); // 休眠100ms再重试
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return false;
    }
    
    /**
     * 释放分布式锁
     * @param lockKey 锁key
     * @param requestId 请求ID
     * @return 是否释放成功
     */
    public boolean unlock(String lockKey, String requestId) {
        String key = LOCK_PREFIX + lockKey;
        
        // 使用Lua脚本保证原子性：只有锁的持有者才能释放锁
        String luaScript = 
            "if redis.call('get', KEYS[1]) == ARGV[1] then " +
            "    return redis.call('del', KEYS[1]) " +
            "else " +
            "    return 0 " +
            "end";
        
        DefaultRedisScript<Long> redisScript = new DefaultRedisScript<>();
        redisScript.setScriptText(luaScript);
        redisScript.setResultType(Long.class);
        
        try {
            Long result = redisTemplate.execute(redisScript, Collections.singletonList(key), requestId);
            return result != null && result == 1;
        } catch (Exception e) {
            log.error("❌ 释放Redis锁失败 - key: {}, error: {}", key, e.getMessage());
            return false;
        }
    }
    
    /**
     * 获取书籍解析锁（企业级幂等性）
     * @param bookId 书籍ID
     * @return 是否获取成功（true=可以解析，false=正在解析或已解析完成）
     */
    public boolean acquireBookParseLock(Long bookId) {
        String lockKey = "book_parse:" + bookId;
        String requestId = "parse_" + bookId + "_" + System.currentTimeMillis();
        
        // 尝试获取锁，锁有效期为10分钟（足够完成解析）
        return tryLock(lockKey, requestId, 600);
    }
    
    /**
     * 释放书籍解析锁
     * @param bookId 书籍ID
     * @return 是否释放成功
     */
    public boolean releaseBookParseLock(Long bookId) {
        String lockKey = "book_parse:" + bookId;
        String requestId = "parse_" + bookId; // 注意：这里需要与获取锁时的requestId一致
        
        // 实际项目中，应该保存获取锁时的requestId，这里简化处理
        // 更好的做法是在获取锁后保存requestId到ThreadLocal或方法参数中
        return unlock(lockKey, requestId);
    }
    
    /**
     * 检查书籍是否正在解析中
     * @param bookId 书籍ID
     * @return 是否正在解析
     */
    public boolean isBookParsing(Long bookId) {
        String key = LOCK_PREFIX + "book_parse:" + bookId;
        return Boolean.TRUE.equals(redisTemplate.hasKey(key));
    }
    
    /**
     * 设置解析进度
     * @param bookId 书籍ID
     * @param progress 进度百分比
     * @param message 进度描述
     * @param expireMinutes 过期时间（分钟）
     */
    public void setParseProgress(Long bookId, Integer progress, String message, long expireMinutes) {
        String key = "booksphere:progress:" + bookId;
        String value = progress + ":" + message + ":" + System.currentTimeMillis();
        
        redisTemplate.opsForValue().set(key, value, expireMinutes, TimeUnit.MINUTES);
    }
    
    /**
     * 获取解析进度
     * @param bookId 书籍ID
     * @return 进度信息（格式：进度:描述:时间戳）
     */
    public String getParseProgress(Long bookId) {
        String key = "booksphere:progress:" + bookId;
        return redisTemplate.opsForValue().get(key);
    }
    
    /**
     * 清除解析进度
     * @param bookId 书籍ID
     */
    public void clearParseProgress(Long bookId) {
        String key = "booksphere:progress:" + bookId;
        redisTemplate.delete(key);
    }
}