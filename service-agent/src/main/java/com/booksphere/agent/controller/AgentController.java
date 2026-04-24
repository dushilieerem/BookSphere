package com.booksphere.agent.controller;

import com.booksphere.agent.dto.ChatRequest;
import com.booksphere.agent.dto.ChatResponse;
import com.booksphere.agent.service.AgentOrchestrationService;
import com.booksphere.result.Result;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * BookMate Agent HTTP API控制器
 * 交互层：被动接收用户聊天消息
 */
@Slf4j
@RestController
@RequestMapping("/agent")
@RequiredArgsConstructor
public class AgentController {
    
    private final AgentOrchestrationService agentOrchestrationService;
    
    /**
     * 用户主动聊天接口
     * POST /agent/chat
     * 强制JWT Token身份校验（由网关处理）
     */
    @PostMapping("/chat")
    public Result<ChatResponse> chat(@Valid @RequestBody ChatRequest request,
                                     @RequestHeader("X-User-Id") Long userId) {
        log.info("用户主动聊天 - userId: {}, message: {}", userId, request.getMessage());
        
        try {
            // 设置用户ID
            request.setUserId(userId);
            
            // 调用规划层处理用户消息
            ChatResponse response = agentOrchestrationService.handleUserMessage(request);
            
            return Result.success(response);
        } catch (Exception e) {
            log.error("处理用户聊天消息失败 - userId: {}", userId, e);
            return Result.error("聊天处理失败: " + e.getMessage());
        }
    }
    
    /**
     * 获取聊天历史
     * GET /agent/history
     */
    @GetMapping("/history")
    public Result<?> getChatHistory(@RequestHeader("X-User-Id") Long userId) {
        log.info("获取聊天历史 - userId: {}", userId);
        
        try {
            // 从记忆层获取聊天历史
            var history = agentOrchestrationService.getChatHistory(userId);
            return Result.success(history);
        } catch (Exception e) {
            log.error("获取聊天历史失败 - userId: {}", userId, e);
            return Result.error("获取聊天历史失败: " + e.getMessage());
        }
    }
}