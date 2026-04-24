package com.booksphere.agent.service;

import com.booksphere.agent.dto.ChatRequest;
import com.booksphere.agent.dto.ChatResponse;
import com.booksphere.agent.event.AgentEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * BookMate Agent 规划层服务
 * 核心大脑：负责意图路由和任务拆解
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentOrchestrationService {
    
    private final IceBreakerAgent iceBreakerAgent;
    private final DeepDiscussionAgent deepDiscussionAgent;
    private final MemoryService memoryService;
    
    /**
     * 处理用户主动发送的消息
     * 根据设计规范进行意图路由
     */
    public ChatResponse handleUserMessage(ChatRequest request) {
        log.info("处理用户消息 - userId: {}, message: {}", request.getUserId(), request.getMessage());
        
        // 1. 保存用户消息到短期记忆
        memoryService.saveShortTermMemory(request.getUserId(), "user", request.getMessage());
        
        // 2. 意图路由：用户主动聊天 -> 深度探讨Agent
        // 根据设计规范，用户长篇大论的回复路由到深度探讨子智能体
        ChatResponse response = deepDiscussionAgent.process(request);
        
        // 3. 保存Agent回复到短期记忆
        memoryService.saveShortTermMemory(request.getUserId(), "assistant", response.getContent());
        
        // 4. 如果对话质量高，保存到长期记忆
        if (isHighQualityDialogue(request.getMessage(), response.getContent())) {
            memoryService.saveLongTermMemory(request.getUserId(), request.getMessage(), response.getContent());
        }
        
        return response;
    }
    
    /**
     * 处理书籍状态变更事件
     * 用户刚读完书，触发破冰搭讪
     */
    public void handleBookStatusChange(AgentEvent event) {
        log.info("处理书籍状态变更事件 - userId: {}, bookId: {}", event.getUserId(), event.getBookId());
        
        // 1. 频率控制：检查是否今天已经搭讪过
        if (memoryService.isIceBreakerToday(event.getUserId())) {
            log.info("今天已经搭讪过，跳过 - userId: {}", event.getUserId());
            return;
        }
        
        // 2. 路由到破冰搭讪Agent
        iceBreakerAgent.initiateConversation(event);
        
        // 3. 记录搭讪时间
        memoryService.recordIceBreakerTime(event.getUserId());
    }
    
    /**
     * 处理夜间阅读事件
     */
    public void handleNightReading(AgentEvent event) {
        log.info("处理夜间阅读事件 - userId: {}", event.getUserId());
        
        // 夜间关怀逻辑
        // 可以发送提醒消息，如："夜深了，注意休息哦~"
    }
    
    /**
     * 处理兴趣变更事件
     */
    public void handleInterestChange(AgentEvent event) {
        log.info("处理兴趣变更事件 - userId: {}", event.getUserId());
        
        // 更新用户画像
        memoryService.updateUserProfile(event.getUserId(), event.getData());
    }
    
    /**
     * 处理系统定时触发事件
     */
    public void handleScheduledTrigger(AgentEvent event) {
        log.info("处理系统定时触发事件 - userId: {}", event.getUserId());
        
        // 定时关怀逻辑
        // 例如：每周一次的学习进度询问
    }
    
    /**
     * 获取聊天历史
     */
    public Object getChatHistory(Long userId) {
        return memoryService.getChatHistory(userId);
    }
    
    /**
     * 判断是否为高质量对话
     * 用于决定是否保存到长期记忆
     */
    private boolean isHighQualityDialogue(String userMessage, String agentResponse) {
        // 简单的质量判断逻辑
        // 1. 对话长度适中
        // 2. 包含有意义的讨论内容
        // 3. 不包含简单问候语
        
        int userLength = userMessage.length();
        int agentLength = agentResponse.length();
        
        // 对话长度在20-500字符之间
        boolean lengthValid = userLength >= 20 && userLength <= 500 &&
                             agentLength >= 20 && agentLength <= 500;
        
        // 不包含简单的问候语
        boolean notSimpleGreeting = !userMessage.matches("(?i).*(你好|嗨|hello|hi).*") ||
                                   userLength > 30;
        
        return lengthValid && notSimpleGreeting;
    }
}