package com.booksphere.readingpartner.service.orchestration;

import com.booksphere.readingpartner.context.UserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * 会话状态机管理服务
 * 基于Redis维护当前会话的Session状态机
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SessionStateService {
    
    private final ReactiveRedisTemplate<String, Object> redisTemplate;
    
    // 会话过期时间：30分钟
    private static final Duration SESSION_TTL = Duration.ofMinutes(30);
    
    // 状态机键前缀
    private static final String SESSION_KEY_PREFIX = "reading:session:";
    private static final String STATE_KEY_PREFIX = "reading:state:";
    
    /**
     * 获取或创建会话
     */
    public Mono<SessionState> getOrCreateSession() {
        Long userId = UserContext.requireUserId();
        Long bookId = UserContext.getBookId();
        
        String sessionKey = buildSessionKey(userId, bookId);
        String stateKey = buildStateKey(userId, bookId);
        
        return redisTemplate.opsForValue().get(sessionKey)
                .switchIfEmpty(Mono.defer(() -> createNewSession(userId, bookId)))
                .map(state -> {
                    SessionState sessionState = (SessionState) state;
                    log.debug("获取会话状态 - userId: {}, bookId: {}, state: {}", 
                            userId, bookId, sessionState);
                    return sessionState;
                });
    }
    
    /**
     * 创建新会话
     */
    private Mono<SessionState> createNewSession(Long userId, Long bookId) {
        SessionState newState = SessionState.createInitialState(userId, bookId);
        
        String sessionKey = buildSessionKey(userId, bookId);
        String stateKey = buildStateKey(userId, bookId);
        
        return redisTemplate.opsForValue().set(sessionKey, newState, SESSION_TTL)
                .then(redisTemplate.opsForValue().set(stateKey, newState.getCurrentState(), SESSION_TTL))
                .thenReturn(newState)
                .doOnSuccess(state -> 
                        log.info("创建新会话 - userId: {}, bookId: {}, state: {}", 
                                userId, bookId, state));
    }
    
    /**
     * 更新会话状态
     */
    public Mono<SessionState> updateSessionState(String newState, Map<String, Object> metadata) {
        Long userId = UserContext.requireUserId();
        Long bookId = UserContext.getBookId();
        
        String sessionKey = buildSessionKey(userId, bookId);
        String stateKey = buildStateKey(userId, bookId);
        
        return redisTemplate.opsForValue().get(sessionKey)
                .switchIfEmpty(Mono.defer(() -> createNewSession(userId, bookId)))
                .flatMap(existingState -> {
                    SessionState sessionState = (SessionState) existingState;
                    sessionState.transitionTo(newState, metadata);
                    
                    return redisTemplate.opsForValue().set(sessionKey, sessionState, SESSION_TTL)
                            .then(redisTemplate.opsForValue().set(stateKey, newState, SESSION_TTL))
                            .thenReturn(sessionState);
                })
                .doOnSuccess(state -> 
                        log.debug("更新会话状态 - userId: {}, bookId: {}, newState: {}", 
                                userId, bookId, newState));
    }
    
    /**
     * 获取当前状态
     */
    public Mono<String> getCurrentState() {
        Long userId = UserContext.requireUserId();
        Long bookId = UserContext.getBookId();
        
        String stateKey = buildStateKey(userId, bookId);
        
        return redisTemplate.opsForValue().get(stateKey)
                .map(state -> (String) state)
                .defaultIfEmpty("initial")
                .doOnNext(state -> 
                        log.debug("获取当前状态 - userId: {}, bookId: {}, state: {}", 
                                userId, bookId, state));
    }
    
    /**
     * 添加对话历史
     */
    public Mono<Void> addConversationHistory(String role, String content) {
        Long userId = UserContext.requireUserId();
        Long bookId = UserContext.getBookId();
        
        String sessionKey = buildSessionKey(userId, bookId);
        
        return redisTemplate.opsForValue().get(sessionKey)
                .switchIfEmpty(Mono.defer(() -> createNewSession(userId, bookId)))
                .flatMap(state -> {
                    SessionState sessionState = (SessionState) state;
                    sessionState.addConversation(role, content);
                    
                    return redisTemplate.opsForValue().set(sessionKey, sessionState, SESSION_TTL)
                            .then();
                })
                .doOnSuccess(v -> 
                        log.debug("添加对话历史 - userId: {}, bookId: {}, role: {}", 
                                userId, bookId, role));
    }
    
    /**
     * 获取对话历史
     */
    public Mono<SessionState> getSessionWithHistory() {
        Long userId = UserContext.requireUserId();
        Long bookId = UserContext.getBookId();
        
        String sessionKey = buildSessionKey(userId, bookId);
        
        return redisTemplate.opsForValue().get(sessionKey)
                .switchIfEmpty(Mono.defer(() -> createNewSession(userId, bookId)))
                .map(state -> (SessionState) state)
                .doOnNext(state -> 
                        log.debug("获取会话历史 - userId: {}, bookId: {}, historySize: {}", 
                                userId, bookId, state.getConversationHistory().size()));
    }
    
    /**
     * 清理会话
     */
    public Mono<Boolean> clearSession() {
        Long userId = UserContext.requireUserId();
        Long bookId = UserContext.getBookId();
        
        String sessionKey = buildSessionKey(userId, bookId);
        String stateKey = buildStateKey(userId, bookId);
        
        return redisTemplate.delete(sessionKey, stateKey)
                .map(count -> count > 0)
                .doOnSuccess(deleted -> 
                        log.info("清理会话 - userId: {}, bookId: {}, deleted: {}", 
                                userId, bookId, deleted));
    }
    
    /**
     * 更新会话元数据
     */
    public Mono<SessionState> updateMetadata(String key, Object value) {
        Long userId = UserContext.requireUserId();
        Long bookId = UserContext.getBookId();
        
        String sessionKey = buildSessionKey(userId, bookId);
        
        return redisTemplate.opsForValue().get(sessionKey)
                .switchIfEmpty(Mono.defer(() -> createNewSession(userId, bookId)))
                .flatMap(state -> {
                    SessionState sessionState = (SessionState) state;
                    sessionState.updateMetadata(key, value);
                    
                    return redisTemplate.opsForValue().set(sessionKey, sessionState, SESSION_TTL)
                            .thenReturn(sessionState);
                })
                .doOnSuccess(state -> 
                        log.debug("更新会话元数据 - userId: {}, bookId: {}, key: {}, value: {}", 
                                userId, bookId, key, value));
    }
    
    /**
     * 构建会话键
     */
    private String buildSessionKey(Long userId, Long bookId) {
        if (bookId != null) {
            return SESSION_KEY_PREFIX + userId + ":" + bookId;
        }
        return SESSION_KEY_PREFIX + userId;
    }
    
    /**
     * 构建状态键
     */
    private String buildStateKey(Long userId, Long bookId) {
        if (bookId != null) {
            return STATE_KEY_PREFIX + userId + ":" + bookId;
        }
        return STATE_KEY_PREFIX + userId;
    }
    
    /**
     * 会话状态类
     */
    public static class SessionState {
        private final Long userId;
        private final Long bookId;
        private String currentState;
        private final Map<String, Object> metadata;
        private final Map<String, Object> conversationHistory;
        private final long createdAt;
        private long updatedAt;
        
        private SessionState(Long userId, Long bookId, String currentState, 
                           Map<String, Object> metadata, Map<String, Object> conversationHistory,
                           long createdAt, long updatedAt) {
            this.userId = userId;
            this.bookId = bookId;
            this.currentState = currentState;
            this.metadata = metadata;
            this.conversationHistory = conversationHistory;
            this.createdAt = createdAt;
            this.updatedAt = updatedAt;
        }
        
        public static SessionState createInitialState(Long userId, Long bookId) {
            long now = System.currentTimeMillis();
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("turn_count", 0);
            metadata.put("last_intent", null);
            metadata.put("reading_progress", 0);
            
            Map<String, Object> history = new HashMap<>();
            history.put("messages", new java.util.ArrayList<Map<String, Object>>());
            
            return new SessionState(userId, bookId, "initial", metadata, history, now, now);
        }
        
        public void transitionTo(String newState, Map<String, Object> transitionMetadata) {
            this.currentState = newState;
            this.updatedAt = System.currentTimeMillis();
            
            if (transitionMetadata != null) {
                this.metadata.putAll(transitionMetadata);
            }
            
            // 更新对话轮次
            Integer turnCount = (Integer) metadata.getOrDefault("turn_count", 0);
            metadata.put("turn_count", turnCount + 1);
        }
        
        public void addConversation(String role, String content) {
            @SuppressWarnings("unchecked")
            java.util.List<Map<String, Object>> messages = 
                    (java.util.List<Map<String, Object>>) conversationHistory.get("messages");
            
            Map<String, Object> message = new HashMap<>();
            message.put("role", role);
            message.put("content", content);
            message.put("timestamp", System.currentTimeMillis());
            
            messages.add(message);
            
            // 限制历史长度，防止内存溢出
            if (messages.size() > 20) {
                messages.remove(0);
            }
            
            this.updatedAt = System.currentTimeMillis();
        }
        
        public void updateMetadata(String key, Object value) {
            metadata.put(key, value);
            this.updatedAt = System.currentTimeMillis();
        }
        
        // Getters
        public Long getUserId() { return userId; }
        public Long getBookId() { return bookId; }
        public String getCurrentState() { return currentState; }
        public Map<String, Object> getMetadata() { return metadata; }
        public Map<String, Object> getConversationHistory() { return conversationHistory; }
        public long getCreatedAt() { return createdAt; }
        public long getUpdatedAt() { return updatedAt; }
        
        public int getTurnCount() {
            return (Integer) metadata.getOrDefault("turn_count", 0);
        }
        
        public String getLastIntent() {
            return (String) metadata.get("last_intent");
        }
        
        @Override
        public String toString() {
            return String.format("SessionState{userId=%s, bookId=%s, state='%s', turns=%d}", 
                    userId, bookId, currentState, getTurnCount());
        }
    }
}