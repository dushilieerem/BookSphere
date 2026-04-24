package com.booksphere.agent.service;

import com.booksphere.agent.event.AgentEvent;
import com.booksphere.agent.tool.BookQueryTool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * 破冰搭讪子智能体
 * 专门处理用户刚读完书时的简短搭讪
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IceBreakerAgent {
    
    private final ChatClient chatClient;
    private final BookQueryTool bookQueryTool;
    private final MemoryService memoryService;
    
    /**
     * 发起破冰对话
     */
    public void initiateConversation(AgentEvent event) {
        log.info("发起破冰对话 - userId: {}, bookId: {}", event.getUserId(), event.getBookId());
        
        try {
            // 1. 查询书籍信息
            String bookInfo = bookQueryTool.queryBookSummary(event.getBookId());
            
            // 2. 生成搭讪消息（使用CoT + Reflection机制）
            String iceBreakerMessage = generateIceBreakerMessage(event.getUserId(), bookInfo);
            
            // 3. 自我反思：检查消息质量
            if (!passSelfReflection(iceBreakerMessage)) {
                log.warn("破冰消息未通过自我反思，重新生成 - userId: {}", event.getUserId());
                iceBreakerMessage = regenerateIceBreakerMessage(event.getUserId(), bookInfo);
            }
            
            // 4. 发送消息给用户（通过WebSocket或推送）
            sendMessageToUser(event.getUserId(), iceBreakerMessage);
            
            // 5. 保存到记忆
            memoryService.saveShortTermMemory(event.getUserId(), "assistant", iceBreakerMessage);
            
            log.info("破冰对话发送成功 - userId: {}, message: {}", event.getUserId(), iceBreakerMessage);
            
        } catch (Exception e) {
            log.error("发起破冰对话失败 - userId: {}", event.getUserId(), e);
        }
    }
    
    /**
     * 生成破冰消息
     * 使用思维链（CoT）生成简短、自然的搭讪消息
     */
    private String generateIceBreakerMessage(Long userId, String bookInfo) {
        // 获取用户的历史兴趣
        String userInterests = memoryService.getUserInterests(userId);
        
        // 构建Prompt模板
        String promptTemplate = """
                你是一个友好的虚拟书友，需要给刚读完书的用户发送破冰消息。
                
                书籍信息：{bookInfo}
                用户兴趣：{userInterests}
                
                请按照以下步骤思考：
                1. 分析书籍的核心主题
                2. 结合用户的历史兴趣
                3. 生成一个简短、自然的问题，引发用户讨论兴趣
                4. 避免使用"您好"、"请问"等客服用语
                5. 字数控制在30-50字
                
                最终输出：只输出生成的破冰消息，不要包含思考过程。
                """;
        
        PromptTemplate template = new PromptTemplate(promptTemplate);
        Prompt prompt = template.create(Map.of(
                "bookInfo", bookInfo,
                "userInterests", userInterests
        ));
        
        ChatResponse response = chatClient.prompt(prompt)
                .call()
                .chatResponse();
        
        return response.getResult().getOutput().getContent();
    }
    
    /**
     * 自我反思机制
     * 检查消息是否符合破冰搭讪的要求
     */
    private boolean passSelfReflection(String message) {
        // 反思标准（根据设计规范）：
        // 1. 是否包含客服用语
        // 2. 字数是否超标
        // 3. 是否过于正式
        
        // 检查客服用语
        if (message.contains("您好") || message.contains("请问") || 
            message.contains("亲") || message.contains("亲爱")) {
            return false;
        }
        
        // 检查字数（30-50字）
        int length = message.length();
        if (length < 15 || length > 60) {
            return false;
        }
        
        // 检查是否包含问号（破冰消息最好是问题）
        if (!message.contains("？") && !message.contains("?")) {
            return false;
        }
        
        return true;
    }
    
    /**
     * 重新生成破冰消息
     */
    private String regenerateIceBreakerMessage(Long userId, String bookInfo) {
        String promptTemplate = """
                重新生成破冰消息，要求：
                1. 绝对不要使用"您好"、"请问"等客服用语
                2. 要像朋友一样自然
                3. 字数控制在30字左右
                4. 以问句结束
                5. 可以适当使用表情符号
                
                书籍信息：{bookInfo}
                
                示例：
                错误："您好，请问您对这本书有什么看法？"
                正确："刚看完这本书呀！结尾那个反转太绝了，你觉得呢？😄"
                """;
        
        PromptTemplate template = new PromptTemplate(promptTemplate);
        Prompt prompt = template.create(Map.of("bookInfo", bookInfo));
        
        ChatResponse response = chatClient.prompt(prompt)
                .call()
                .chatResponse();
        
        return response.getResult().getOutput().getContent();
    }
    
    /**
     * 发送消息给用户
     */
    private void sendMessageToUser(Long userId, String message) {
        // 这里可以通过WebSocket、推送服务等方式发送消息
        // 暂时用日志模拟
        log.info("发送消息给用户 - userId: {}, message: {}", userId, message);
        
        // TODO: 集成WebSocket推送
        // webSocketService.sendMessage(userId, message);
    }
}