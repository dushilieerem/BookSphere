package com.booksphere.readingpartner.memory;

import com.booksphere.readingpartner.context.UserContext;
import com.knuddels.jtokkit.Encodings;
import com.knuddels.jtokkit.api.Encoding;
import com.knuddels.jtokkit.api.EncodingRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.*;

/**
 * 记忆管理服务
 * 实现短期滑窗记忆与Token熔断机制
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MemoryManagementService {
    
    private final ReactiveRedisTemplate<String, Object> redisTemplate;
    
    // Token计数器
    private final EncodingRegistry registry = Encodings.newDefaultEncodingRegistry();
    // 修复点 1：JTokkit 的 getEncoding 返回的是 Optional<Encoding>，需要调用 .orElseThrow()
    private final Encoding encoding = registry.getEncoding("cl100k_base").orElseThrow(); 
    
    // Redis Key前缀
    private static final String CONVERSATION_KEY_PREFIX = "reading:conv:";
    private static final String SUMMARY_KEY_PREFIX = "reading:summary:";
    private static final String TOKEN_COUNT_KEY_PREFIX = "reading:tokens:";
    
    // 配置参数
    private static final int MAX_CONVERSATION_TURNS = 20; 
    private static final int MAX_TOKENS_PER_TURN = 1000; 
    private static final int TOTAL_TOKEN_LIMIT = 3000; 
    private static final int SUMMARY_TRIGGER_TOKENS = 2500; 
    
    private static final Duration CONVERSATION_TTL = Duration.ofHours(2);
    private static final Duration SUMMARY_TTL = Duration.ofDays(7);
    
    /**
     * 保存对话到短期记忆
     */
    public Mono<Void> saveConversation(String role, String content) {
        Long userId = UserContext.requireUserId();
        Long bookId = UserContext.getBookId();
        
        String convKey = buildConversationKey(userId, bookId);
        String tokenKey = buildTokenCountKey(userId, bookId);
        
        return Mono.zip(
                redisTemplate.opsForList().rightPush(convKey, buildMessage(role, content))
                        .flatMap(size -> {
                            if (size > MAX_CONVERSATION_TURNS * 2) { 
                                return redisTemplate.opsForList().leftPop(convKey).thenReturn(size - 1);
                            }
                            return Mono.just(size);
                        })
                        .flatMap(size -> redisTemplate.expire(convKey, CONVERSATION_TTL)),
                updateTokenCount(tokenKey, content)
        ).then();
    }
    
    /**
     * 获取对话历史
     */
    public Mono<List<Map<String, Object>>> getConversationHistory() {
        Long userId = UserContext.requireUserId();
        Long bookId = UserContext.getBookId();
        
        String convKey = buildConversationKey(userId, bookId);
        
        // 修复点 2：Reactive Redis 的 range 返回的是 Flux<Object>。
        // 需要使用 collectList() 将流中的所有消息收集为一个 Mono<List<Object>>，才能匹配返回类型。
        return redisTemplate.opsForList().range(convKey, 0, -1)
                .collectList() 
                .map(list -> {
                    List<Map<String, Object>> messages = new ArrayList<>();
                    for (Object obj : list) {
                        if (obj instanceof Map) {
                            @SuppressWarnings("unchecked")
                            Map<String, Object> message = (Map<String, Object>) obj;
                            messages.add(message);
                        }
                    }
                    return messages;
                })
                .defaultIfEmpty(Collections.emptyList());
    }
    
    /**
     * 获取格式化后的对话历史（用于Prompt）
     */
    public Mono<String> getFormattedConversationHistory() {
        return getConversationHistory()
                .map(messages -> {
                    StringBuilder sb = new StringBuilder();
                    sb.append("【对话历史】\n");
                    
                    for (Map<String, Object> message : messages) {
                        String role = (String) message.get("role");
                        String content = (String) message.get("content");
                        sb.append(role).append(": ").append(content).append("\n");
                    }
                    
                    return sb.toString();
                });
    }
    
    /**
     * 检查Token限制并触发摘要压缩
     */
    public Mono<Boolean> checkAndCompressIfNeeded() {
        Long userId = UserContext.requireUserId();
        Long bookId = UserContext.getBookId();
        
        String tokenKey = buildTokenCountKey(userId, bookId);
        String convKey = buildConversationKey(userId, bookId);
        String summaryKey = buildSummaryKey(userId, bookId);
        
        return getCurrentTokenCount(tokenKey)
                .flatMap(currentTokens -> {
                    if (currentTokens >= SUMMARY_TRIGGER_TOKENS) {
                        log.info("触发对话摘要压缩 - userId: {}, bookId: {}, tokens: {}", 
                                userId, bookId, currentTokens);
                        return compressConversation(convKey, summaryKey, tokenKey);
                    }
                    return Mono.just(false);
                });
    }
    
    /**
     * 压缩对话历史
     */
    private Mono<Boolean> compressConversation(String convKey, String summaryKey, String tokenKey) {
        return getConversationHistory()
                .flatMap(messages -> {
                    if (messages.size() < 10) {
                        return Mono.just(false); 
                    }
                    
                    List<Map<String, Object>> earlyMessages = messages.subList(0, Math.min(10, messages.size()));
                    String summary = generateSummary(earlyMessages);
                    
                    Map<String, Object> summaryMessage = new HashMap<>();
                    summaryMessage.put("role", "system");
                    summaryMessage.put("content", "前序记忆摘要: " + summary);
                    summaryMessage.put("timestamp", System.currentTimeMillis());
                    summaryMessage.put("is_summary", true);
                    
                    return Mono.zip(
                            redisTemplate.opsForValue().set(summaryKey, summaryMessage, SUMMARY_TTL),
                            redisTemplate.opsForList().trim(convKey, earlyMessages.size(), -1)
                                    .then(redisTemplate.opsForList().leftPush(convKey, summaryMessage)),
                            redisTemplate.opsForValue().set(tokenKey, estimateTokens(summary), CONVERSATION_TTL)
                    ).map(tuple -> true);
                })
                .doOnSuccess(compressed -> {
                    if (compressed) {
                        log.info("对话压缩完成");
                    }
                })
                .onErrorReturn(false);
    }
    
    /**
     * 生成对话摘要
     */
    private String generateSummary(List<Map<String, Object>> messages) {
        StringBuilder summary = new StringBuilder();
        summary.append("用户讨论了以下主题: ");
        
        Set<String> topics = new HashSet<>();
        for (Map<String, Object> message : messages) {
            String role = (String) message.get("role");
            String content = (String) message.get("content");
            
            if ("user".equals(role)) {
                String[] words = content.split("\\s+");
                for (String word : words) {
                    if (word.length() > 2 && !isStopWord(word)) {
                        topics.add(word);
                        if (topics.size() >= 5) break;
                    }
                }
            }
        }
        
        summary.append(String.join("、", topics));
        summary.append("。");
        
        return summary.toString();
    }
    
    /**
     * 获取当前Token计数
     */
    public Mono<Integer> getCurrentTokenCount() {
        Long userId = UserContext.requireUserId();
        Long bookId = UserContext.getBookId();
        
        String tokenKey = buildTokenCountKey(userId, bookId);
        return getCurrentTokenCount(tokenKey);
    }
    
    private Mono<Integer> getCurrentTokenCount(String tokenKey) {
        return redisTemplate.opsForValue().get(tokenKey)
                .map(count -> {
                    if (count instanceof Integer) {
                        return (Integer) count;
                    } else if (count instanceof String) {
                        return Integer.parseInt((String) count);
                    }
                    return 0;
                })
                .defaultIfEmpty(0);
    }
    
    /**
     * 更新Token计数
     */
    private Mono<Integer> updateTokenCount(String tokenKey, String content) {
        int newTokens = countTokens(content);
        
        return redisTemplate.opsForValue().get(tokenKey)
                .defaultIfEmpty(0)
                .flatMap(currentCount -> {
                    int current = 0;
                    if (currentCount instanceof Integer) {
                        current = (Integer) currentCount;
                    } else if (currentCount instanceof String) {
                        current = Integer.parseInt((String) currentCount);
                    }
                    
                    int updated = current + newTokens;
                    
                    if (updated > TOTAL_TOKEN_LIMIT) {
                        log.warn("Token计数超过限制 - current: {}, added: {}, total: {}", 
                                current, newTokens, updated);
                        updated = Math.min(updated, TOTAL_TOKEN_LIMIT);
                    }
                    
                    return redisTemplate.opsForValue().set(tokenKey, updated, CONVERSATION_TTL)
                            .thenReturn(updated);
                });
    }
    
    /**
     * 检查单个消息的Token限制
     */
    public boolean checkMessageTokenLimit(String content) {
        int tokens = countTokens(content);
        if (tokens > MAX_TOKENS_PER_TURN) {
            log.warn("消息Token数超过限制 - tokens: {}, limit: {}", tokens, MAX_TOKENS_PER_TURN);
            return false;
        }
        return true;
    }
    
    /**
     * 清理用户的所有记忆
     */
    public Mono<Boolean> clearUserMemory() {
        Long userId = UserContext.requireUserId();
        Long bookId = UserContext.getBookId();
        
        String convKey = buildConversationKey(userId, bookId);
        String tokenKey = buildTokenCountKey(userId, bookId);
        String summaryKey = buildSummaryKey(userId, bookId);
        
        return redisTemplate.delete(convKey, tokenKey, summaryKey)
                .map(count -> count > 0)
                .doOnSuccess(deleted -> {
                    if (deleted) {
                        log.info("清理用户记忆 - userId: {}, bookId: {}", userId, bookId);
                    }
                });
    }
    
    /**
     * 获取记忆统计信息
     */
    public Mono<Map<String, Object>> getMemoryStats() {
        Long userId = UserContext.requireUserId();
        Long bookId = UserContext.getBookId();
        
        String convKey = buildConversationKey(userId, bookId);
        String tokenKey = buildTokenCountKey(userId, bookId);
        
        return Mono.zip(
                redisTemplate.opsForList().size(convKey).defaultIfEmpty(0L),
                getCurrentTokenCount(tokenKey),
                redisTemplate.getExpire(convKey).defaultIfEmpty(Duration.ZERO)
        ).map(tuple -> {
            Map<String, Object> stats = new HashMap<>();
            stats.put("conversation_count", tuple.getT1() / 2); 
            stats.put("total_tokens", tuple.getT2());
            stats.put("ttl_seconds", tuple.getT3().getSeconds());
            stats.put("token_limit", TOTAL_TOKEN_LIMIT);
            stats.put("compression_threshold", SUMMARY_TRIGGER_TOKENS);
            return stats;
        });
    }
    
    /**
     * 构建消息对象
     */
    private Map<String, Object> buildMessage(String role, String content) {
        Map<String, Object> message = new HashMap<>();
        message.put("role", role);
        message.put("content", content);
        message.put("timestamp", System.currentTimeMillis());
        message.put("tokens", countTokens(content));
        return message;
    }
    
    /**
     * 计算Token数量
     */
    private int countTokens(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        
        try {
            return encoding.countTokens(text);
        } catch (Exception e) {
            log.error("Token计数失败，使用估算", e);
            int chineseChars = text.replaceAll("[^\\u4e00-\\u9fa5]", "").length();
            int englishWords = text.split("\\s+").length;
            return (int) (chineseChars * 1.3 + englishWords * 0.75);
        }
    }
    
    /**
     * 估算Token数量（用于摘要）
     */
    private int estimateTokens(String text) {
        return Math.max(10, text.length() / 4); 
    }
    
    /**
     * 判断是否为停用词
     */
    private boolean isStopWord(String word) {
        Set<String> stopWords = Set.of(
                "的", "了", "在", "是", "我", "有", "和", "就",
                "不", "人", "都", "一", "一个", "上", "也", "很",
                "到", "说", "要", "去", "你", "会", "着", "没有",
                "看", "好", "自己", "这", "那", "什么", "怎么"
        );
        
        return stopWords.contains(word.toLowerCase());
    }
    
    /**
     * 构建Redis Key
     */
    private String buildConversationKey(Long userId, Long bookId) {
        if (bookId != null) {
            return CONVERSATION_KEY_PREFIX + userId + ":" + bookId;
        }
        return CONVERSATION_KEY_PREFIX + userId;
    }
    
    private String buildTokenCountKey(Long userId, Long bookId) {
        if (bookId != null) {
            return TOKEN_COUNT_KEY_PREFIX + userId + ":" + bookId;
        }
        return TOKEN_COUNT_KEY_PREFIX + userId;
    }
    
    private String buildSummaryKey(Long userId, Long bookId) {
        if (bookId != null) {
            return SUMMARY_KEY_PREFIX + userId + ":" + bookId;
        }
        return SUMMARY_KEY_PREFIX + userId;
    }
}