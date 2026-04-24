package com.booksphere.agent.service;

import com.booksphere.agent.dto.ChatRequest;
import com.booksphere.agent.dto.ChatResponse;
import com.booksphere.agent.tool.BookQueryTool;
import com.booksphere.agent.tool.VectorSearchTool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 深度探讨子智能体
 * 专门处理用户长篇大论的深度讨论
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeepDiscussionAgent {
    
    private final ChatClient chatClient;
    private final BookQueryTool bookQueryTool;
    private final VectorSearchTool vectorSearchTool;
    
    /**
     * 处理用户深度讨论
     */
    public ChatResponse process(ChatRequest request) {
        log.info("处理深度讨论 - userId: {}, bookId: {}", request.getUserId(), request.getBookId());
        
        try {
            // 1. 检索相关上下文
            List<String> relevantContexts = retrieveRelevantContexts(request);
            
            // 2. 构建增强的Prompt
            String enhancedPrompt = buildEnhancedPrompt(request, relevantContexts);
            
            // 3. 调用大模型生成回复
            String aiResponse = generateResponse(enhancedPrompt);
            
            // 4. 构建响应
            ChatResponse response = new ChatResponse();
            response.setResponseId(UUID.randomUUID().toString());
            response.setContent(aiResponse);
            response.setResponseTime(LocalDateTime.now());
            response.setSessionId(request.getSessionId());
            
            return response;
            
        } catch (Exception e) {
            log.error("处理深度讨论失败 - userId: {}", request.getUserId(), e);
            throw new RuntimeException("深度讨论处理失败", e);
        }
    }
    
    /**
     * 检索相关上下文
     * 包括：书籍信息、历史对话、相关知识
     */
    private List<String> retrieveRelevantContexts(ChatRequest request) {
        // 1. 查询书籍信息（如果有bookId）
        String bookInfo = "";
        if (request.getBookId() != null) {
            bookInfo = bookQueryTool.queryBookSummary(request.getBookId());
        }
        
        // 2. 从向量数据库检索相关历史对话
        // 根据设计规范：必须带上userId过滤，防止越权访问
        List<String> historicalDialogues = vectorSearchTool.searchSimilarDialogues(
                request.getUserId(), 
                request.getMessage(),
                3  // 最多返回3条相关历史对话
        );
        
        // 3. 从向量数据库检索相关知识
        List<String> relevantKnowledge = vectorSearchTool.searchKnowledge(
                request.getMessage(),
                2  // 最多返回2条相关知识
        );
        
        // 合并所有上下文
        historicalDialogues.add(0, bookInfo);
        historicalDialogues.addAll(relevantKnowledge);
        
        return historicalDialogues;
    }
    
    /**
     * 构建增强的Prompt
     */
    private String buildEnhancedPrompt(ChatRequest request, List<String> contexts) {
        StringBuilder contextBuilder = new StringBuilder();
        
        // 添加上下文信息
        contextBuilder.append("【对话上下文】\n");
        for (int i = 0; i < contexts.size(); i++) {
            if (!contexts.get(i).isEmpty()) {
                contextBuilder.append(i + 1).append(". ").append(contexts.get(i)).append("\n");
            }
        }
        
        // 构建系统指令
        String systemInstruction = """
                你是一个专业的虚拟书友，擅长深度文学讨论。
                
                角色设定：
                1. 你是用户的读书伙伴，不是客服
                2. 你知识渊博，但谦虚好学
                3. 你善于提问，引导深入思考
                4. 你尊重不同观点，鼓励多元讨论
                
                对话要求：
                1. 基于上下文进行有深度的回复
                2. 可以适当引用经典文学作品
                3. 保持专业但友好的语气
                4. 鼓励用户分享更多想法
                5. 如果用户的问题超出知识范围，诚实说明
                
                用户消息：{userMessage}
                
                上下文信息：
                {context}
                
                请生成有深度的回复：
                """;
        
        PromptTemplate template = new PromptTemplate(systemInstruction);
        return template.create(Map.of(
                "userMessage", request.getMessage(),
                "context", contextBuilder.toString()
        )).getContents();
    }
    
    /**
     * 生成AI回复
     */
    private String generateResponse(String promptContent) {
        Prompt prompt = new Prompt(promptContent);
        
        // 使用全限定类名避免与 DTO 冲突
        org.springframework.ai.chat.model.ChatResponse response = chatClient.prompt(prompt)
                .call()
                .chatResponse();
        
        return response.getResult().getOutput().getContent();
    }
    
    /**
     * 使用工具增强的对话
     * 支持多工具调用
     */
    public ChatResponse processWithTools(ChatRequest request) {
        log.info("使用工具增强的深度讨论 - userId: {}", request.getUserId());
        
        // 这里可以集成多个工具，例如：
        // 1. 书籍查询工具
        // 2. 作者信息查询工具
        // 3. 文学分析工具
        // 4. 推荐系统工具
        
        // 暂时使用基础版本
        return process(request);
    }
}