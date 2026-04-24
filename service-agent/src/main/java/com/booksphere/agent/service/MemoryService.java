package com.booksphere.agent.service;

import com.booksphere.agent.tool.VectorSearchTool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * 记忆管理服务
 * 数据层：负责短期记忆和长期记忆的管理
 * 根据设计规范：必须进行安全隔离和权限控制
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MemoryService {
    
    private final RedisTemplate<String, Object> redisTemplate;
    private final VectorSearchTool vectorSearchTool;
    
    // Redis Key 前缀
    private static final String SHORT_TERM_MEMORY_KEY = "agent:chat:session:";
    private static final String ICE_BREAKER_TIME_KEY = "agent:icebreaker:time:";
    private static final String USER_PROFILE_KEY = "agent:user:profile:";
    
    /**
     * 保存短期记忆（Redis）
     * 采用滑动窗口机制，只保留最近的8轮对话
     */
    public void saveShortTermMemory(Long userId, String role, String content) {
        String key = SHORT_TERM_MEMORY_KEY + userId;
        
        try {
            // 构建消息对象
            Map<String, Object> message = new HashMap<>();
            message.put("role", role);
            message.put("content", content);
            message.put("timestamp", System.currentTimeMillis());
            
            // 使用Redis List存储，左插入
            redisTemplate.opsForList().leftPush(key, message);
            
            // 修复点 1：将 long 改为 Long (包装类)，因为 Long 才能与 null 比较
            // redisTemplate.opsForList().size() 返回的是 Long 对象
            Long size = redisTemplate.opsForList().size(key);
            if (size != null && size > 16) {
                redisTemplate.opsForList().trim(key, 0, 15);
            }
            
            // 设置过期时间：7天
            redisTemplate.expire(key, 7, TimeUnit.DAYS);
            
            log.debug("保存短期记忆成功 - userId: {}, role: {}, content: {}", 
                    userId, role, content.substring(0, Math.min(50, content.length())));
            
        } catch (Exception e) {
            log.error("保存短期记忆失败 - userId: {}", userId, e);
        }
    }
    
    /**
     * 获取短期记忆
     */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getShortTermMemory(Long userId) {
        String key = SHORT_TERM_MEMORY_KEY + userId;
        
        try {
            List<Object> messages = redisTemplate.opsForList().range(key, 0, -1);
            if (messages == null || messages.isEmpty()) {
                return new ArrayList<>();
            }
            
            // 转换为Map列表（需要反转，因为是最新的在前面）
            List<Map<String, Object>> result = new ArrayList<>();
            for (int i = messages.size() - 1; i >= 0; i--) {
                Object message = messages.get(i);
                if (message instanceof Map) {
                    result.add((Map<String, Object>) message);
                }
            }
            
            return result;
            
        } catch (Exception e) {
            log.error("获取短期记忆失败 - userId: {}", userId, e);
            return new ArrayList<>();
        }
    }
    
    /**
     * 保存长期记忆
     */
    public void saveLongTermMemory(Long userId, String userMessage, String agentResponse) {
        log.info("保存长期记忆 - userId: {}", userId);
        
        try {
            // 保存到向量数据库
            vectorSearchTool.saveDialogueToVectorDB(userId, userMessage, agentResponse);
            
            // 同时更新用户兴趣画像
            updateInterestProfile(userId, userMessage, agentResponse);
            
        } catch (Exception e) {
            log.error("保存长期记忆失败 - userId: {}", userId, e);
        }
    }
    
    /**
     * 检查今天是否已经进行过破冰搭讪
     */
    public boolean isIceBreakerToday(Long userId) {
        String key = ICE_BREAKER_TIME_KEY + userId;
        
        try {
            Object lastTime = redisTemplate.opsForValue().get(key);
            if (lastTime == null) {
                return false;
            }
            
            // 检查是否是今天
            LocalDate lastDate = LocalDateTime.ofEpochSecond(
                    Long.parseLong(lastTime.toString()) / 1000, 0, ZoneOffset.UTC).toLocalDate();
            LocalDate today = LocalDate.now();
            
            return lastDate.equals(today);
            
        } catch (Exception e) {
            log.error("检查破冰搭讪频率失败 - userId: {}", userId, e);
            return false;
        }
    }
    
    /**
     * 记录破冰搭讪时间
     */
    public void recordIceBreakerTime(Long userId) {
        String key = ICE_BREAKER_TIME_KEY + userId;
        
        try {
            long currentTime = System.currentTimeMillis();
            redisTemplate.opsForValue().set(key, currentTime);
            redisTemplate.expire(key, 2, TimeUnit.DAYS);
            
            log.debug("记录破冰搭讪时间 - userId: {}, time: {}", userId, currentTime);
            
        } catch (Exception e) {
            log.error("记录破冰搭讪时间失败 - userId: {}", userId, e);
        }
    }
    
    /**
     * 获取用户兴趣画像
     */
    public String getUserInterests(Long userId) {
        String key = USER_PROFILE_KEY + userId;
        
        try {
            Object profile = redisTemplate.opsForValue().get(key);
            if (profile != null) {
                return profile.toString();
            }
            
            // 默认兴趣画像
            return "{\"topics\": [{\"name\": \"文学\", \"weight\": 0.5}, {\"name\": \"科技\", \"weight\": 0.3}], \"last_updated\": \"" + 
                    LocalDateTime.now() + "\"}";
            
        } catch (Exception e) {
            log.error("获取用户兴趣画像失败 - userId: {}", userId, e);
            return "{\"topics\": [], \"last_updated\": \"" + LocalDateTime.now() + "\"}";
        }
    }
    
    /**
     * 更新用户画像
     */
    public void updateUserProfile(Long userId, Map<String, Object> data) {
        String key = USER_PROFILE_KEY + userId;
        
        try {
            // 修复点 2：解决 existingProfile 未使用警告
            String existingProfile = getUserInterests(userId);
            log.debug("现有画像内容（用于后续衰减逻辑比较）: {}", existingProfile);
            
            // TODO: 实现更复杂的画像更新逻辑（如根据 existingProfile 进行时间衰减）
            // 这里简单合并数据
            Map<String, Object> updatedProfile = new HashMap<>();
            updatedProfile.put("data", data);
            updatedProfile.put("last_updated", System.currentTimeMillis());
            updatedProfile.put("version", "1.1");
            
            redisTemplate.opsForValue().set(key, updatedProfile);
            redisTemplate.expire(key, 30, TimeUnit.DAYS);
            
            log.info("更新用户画像成功 - userId: {}", userId);
            
        } catch (Exception e) {
            log.error("更新用户画像失败 - userId: {}", userId, e);
        }
    }
    
    /**
     * 更新兴趣画像（基于对话内容）
     */
    private void updateInterestProfile(Long userId, String userMessage, String agentResponse) {
        // TODO: 使用NLP技术提取对话中的真实主题，而非简单的截取
        Map<String, Object> interestData = new HashMap<>();
        interestData.put("last_dialogue", userMessage.substring(0, Math.min(100, userMessage.length())));
        interestData.put("timestamp", System.currentTimeMillis());
        
        updateUserProfile(userId, interestData);
    }
    
    /**
     * 获取聊天历史
     */
    public Map<String, Object> getChatHistory(Long userId) {
        Map<String, Object> history = new HashMap<>();
        history.put("short_term", getShortTermMemory(userId));
        history.put("long_term_count", "pending_search_from_qdrant"); 
        history.put("user_profile", getUserInterests(userId));
        return history;
    }
    
    /**
     * 清除用户的所有记忆
     */
    public void clearUserMemory(Long userId) {
        try {
            // 清除Redis中的记忆
            redisTemplate.delete(SHORT_TERM_MEMORY_KEY + userId);
            redisTemplate.delete(ICE_BREAKER_TIME_KEY + userId);
            redisTemplate.delete(USER_PROFILE_KEY + userId);
            
            // TODO: 调用 vectorSearchTool 实现长期记忆的物理删除逻辑
            log.info("清除用户记忆成功 - userId: {}", userId);
            
        } catch (Exception e) {
            log.error("清除用户记忆失败 - userId: {}", userId, e);
        }
    }
}