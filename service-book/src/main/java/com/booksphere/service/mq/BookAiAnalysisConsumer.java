package com.booksphere.service.mq;

import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatOptions;
import com.booksphere.dto.AiAnalysisMessage;
import com.booksphere.entity.Book;
import com.booksphere.service.BookService;
import com.booksphere.service.WebSocketProgressService;
import com.booksphere.util.RedisLockUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;

// 🟢 修复：使用 Spring AI 1.0.0-M2 的正确包导入
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.ChatModel; 
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 书籍AI分析消息消费者
 * 负责对已解析的书籍进行高阶AI分析（摘要、标签、分类等）
 */
@Slf4j
@Service
@RocketMQMessageListener(
        topic = "book-ai-analysis-topic",
        consumerGroup = "book-ai-analysis-consumer-group",
        consumeThreadNumber = 2,
        maxReconsumeTimes = 3
)
public class BookAiAnalysisConsumer implements RocketMQListener<AiAnalysisMessage> {

    @Autowired
    private BookService bookService;

    // 🟢 修复：注入统一的 ChatModel 接口，而不是底层的 DashScopeChatModel
    @Autowired
    private ChatModel chatModel;

    @Autowired
    private RedisLockUtil redisLockUtil;

    @Autowired
    private WebSocketProgressService progressService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void onMessage(AiAnalysisMessage message) {
        Long bookId = message.getBookId();
        Long userId = message.getUserId();
        String messageId = message.getMessageId();

        log.info("🤖 开始消费AI分析消息 - bookId: {}, userId: {}, messageId: {}", bookId, userId, messageId);

        // 幂等性校验
        if (!checkIdempotent(bookId, messageId)) {
            log.warn("⚠️ AI分析消息已处理或正在处理，跳过 - bookId: {}", bookId);
            return;
        }

        // 获取分布式锁
        String lockKey = "book_ai_lock:" + bookId;
        if (!redisLockUtil.tryLockWithRetry(lockKey, messageId, 300, 3000)) {
            log.warn("⚠️ 获取AI分析锁失败，可能正在处理 - bookId: {}", bookId);
            return;
        }

        try {
            // 获取书籍信息
            Book book = bookService.getById(bookId);
            if (book == null || book.getParseStatus() != 2) {
                log.error("❌ 书籍不存在或未解析完成 - bookId: {}, parseStatus: {}", bookId, book != null ? book.getParseStatus() : null);
                return;
            }

            // 🟢 修复：调用 WebSocketProgressService 中真实存在的高阶AI任务方法
            progressService.sendAiAnalysisStart(bookId, userId, "AI智能分析");
            progressService.sendAiAnalysisProgress(bookId, userId, "AI智能分析", 50);

            // 执行AI分析
            String aiSummary = generateAiSummary(book);
            String tags = generateTags(book);
            String category = classifyCategory(book);

            // 更新书籍信息
            book.setAiSummary(aiSummary);
            // ⚠️注意：如果你的Book实体类没加 aiTags 字段，请把下面这行注释掉
            book.setAiTags(tags);
            book.setCategory(category);
            bookService.updateById(book);

            // 🟢 修复：调用完成方法
            progressService.sendAiAnalysisComplete(bookId, userId, "AI智能分析", "AI分析已全部完成");

            log.info("✅ AI分析完成 - bookId: {}, summary length: {}", bookId, aiSummary.length());

        } catch (Exception e) {
            log.error("❌ AI分析失败 - bookId: {}, error: {}", bookId, e.getMessage(), e);
            progressService.sendParseError(bookId, userId, "AI分析失败: " + e.getMessage());
            throw new RuntimeException("AI分析失败，等待重试", e);
        } finally {
            redisLockUtil.unlock(lockKey, messageId);
        }
    }

    /**
     * 幂等性校验：检查Redis中是否已处理过该消息
     */
    private boolean checkIdempotent(Long bookId, String messageId) {
        String processedKey = "booksphere:ai_processed:" + messageId;
        Boolean success = redisLockUtil.setIfAbsent(processedKey, "1", 3600);
        if (Boolean.FALSE.equals(success)) {
            log.info("📌 消息已处理过 - messageId: {}", messageId);
            return false;
        }
        // 检查书籍是否已经有AI摘要
        Book book = bookService.getById(bookId);
        if (book != null && book.getAiSummary() != null && !book.getAiSummary().isEmpty()) {
            log.info("📌 书籍已存在AI摘要，跳过重复分析 - bookId: {}", bookId);
            redisLockUtil.delete(processedKey);
            return false;
        }
        return true;
    }

    /**
     * 生成书籍AI摘要
     */
    private String generateAiSummary(Book book) {
        // ⚠️注意：如果Book没有 description 字段，请把 `book.getDescription()` 替换为 `""` (空字符串) 
        String description = book.getDescription() != null ? book.getDescription() : "无";

        String promptText = String.format(
                "请为以下书籍生成一段200字以内的中文简介摘要：\n标题：《%s》\n作者：%s\n内容简介（原始）：%s",
                book.getTitle(),
                book.getAuthor() != null ? book.getAuthor() : "未知",
                description
        );

        // 🟢 修复：将 0.7f (float) 改为 0.7 (double)
        DashScopeChatOptions options = DashScopeChatOptions.builder()
                .withModel("qwen-plus")
                .withTemperature(0.7)
                .build();

        Prompt prompt = new Prompt(new UserMessage(promptText), options);
        ChatResponse response = chatModel.call(prompt);
        // 🟢 修复：最新 API 使用 getText() 获取回复文本
        return response.getResult().getOutput().getText();
    }

    /**
     * 生成标签（关键词）
     */
    private String generateTags(Book book) {
        String promptText = String.format(
                "请为书籍《%s》生成3~5个标签（用逗号分隔），标签应反映书籍的主题、类型或风格。",
                book.getTitle()
        );

        // 🟢 修复：将 0.5f 改为 0.5
        DashScopeChatOptions options = DashScopeChatOptions.builder()
                .withModel("qwen-turbo")
                .withTemperature(0.5) 
                .build();

        Prompt prompt = new Prompt(new UserMessage(promptText), options);
        ChatResponse response = chatModel.call(prompt);
        // 🟢 修复：最新 API 使用 getText()
        return response.getResult().getOutput().getText();
    }

    /**
     * 分类书籍类别
     */
    private String classifyCategory(Book book) {
        String promptText = String.format(
                "请将书籍《%s》分类到以下类别之一（只输出类别名称）：小说、科技、历史、教育、艺术、生活、其他。",
                book.getTitle()
        );

        // 🟢 修复：将 0.3f 改为 0.3
        DashScopeChatOptions options = DashScopeChatOptions.builder()
                .withModel("qwen-turbo")
                .withTemperature(0.3)
                .build();

        Prompt prompt = new Prompt(new UserMessage(promptText), options);
        ChatResponse response = chatModel.call(prompt);
        // 🟢 修复：最新 API 使用 getText()
        return response.getResult().getOutput().getText().trim();
    }
}