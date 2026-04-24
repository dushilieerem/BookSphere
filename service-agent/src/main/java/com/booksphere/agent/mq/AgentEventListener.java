package com.booksphere.agent.mq;

import com.booksphere.agent.event.AgentEvent;
import com.booksphere.agent.service.AgentOrchestrationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;

/**
 * BookMate Agent RocketMQ事件监听器
 * 交互层：主动感知业务事件
 */
@Slf4j
@Component
@RequiredArgsConstructor
@RocketMQMessageListener(
        topic = "booksphere-agent-events",
        consumerGroup = "bookmate-agent-group"
)
public class AgentEventListener implements RocketMQListener<AgentEvent> {
    
    private final AgentOrchestrationService agentOrchestrationService;
    
    @Override
    public void onMessage(AgentEvent event) {
        log.info("收到Agent事件 - type: {}, userId: {}, bookId: {}", 
                event.getEventType(), event.getUserId(), event.getBookId());
        
        try {
            // 根据事件类型路由到不同的处理逻辑
            switch (event.getEventType()) {
                case BOOK_STATUS_CHANGE:
                    // 用户刚读完书，触发破冰搭讪
                    agentOrchestrationService.handleBookStatusChange(event);
                    break;
                    
                case USER_NIGHT_READING:
                    // 用户夜间阅读，触发关怀提醒
                    agentOrchestrationService.handleNightReading(event);
                    break;
                    
                case USER_INTEREST_CHANGE:
                    // 用户兴趣变更，更新记忆
                    agentOrchestrationService.handleInterestChange(event);
                    break;
                    
                case SYSTEM_SCHEDULED_TRIGGER:
                    // 系统定时触发，进行主动关怀
                    agentOrchestrationService.handleScheduledTrigger(event);
                    break;
                    
                default:
                    log.warn("未知的事件类型: {}", event.getEventType());
            }
        } catch (Exception e) {
            log.error("处理Agent事件失败 - type: {}, userId: {}", 
                    event.getEventType(), event.getUserId(), e);
        }
    }
}