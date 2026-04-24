package com.booksphere.readingpartner.audit;

import com.booksphere.readingpartner.context.UserContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 防剧透输出审计器
 * 第二道防线：代码级反思，防止大模型凭借自身预训练知识进行剧透
 */
@Slf4j
@Component
public class OutputAuditor {
    
    // 页码引用正则表达式，匹配 [Page X] 或 [P.X] 格式
    private static final Pattern PAGE_REF_PATTERN = Pattern.compile(
            "\\[(?:Page\\s+)?(\\d+)\\]|【(?:第)?(\\d+)(?:页)?】",
            Pattern.CASE_INSENSITIVE
    );
    
    // 剧透关键词模式
    private static final Pattern SPOILER_KEYWORD_PATTERN = Pattern.compile(
            "(?i)(结局|结尾|最后|死亡|牺牲|凶手|真相|秘密|反转|惊喜|剧透|spoiler)"
    );
    
    /**
     * 审计输出内容，防止剧透
     * 
     * @param output AI生成的输出内容
     * @param userCurrentPage 用户当前阅读页码
     * @return 审计结果
     */
    public AuditResult auditOutput(String output, Integer userCurrentPage) {
        if (output == null || output.trim().isEmpty()) {
            return AuditResult.safe(output);
        }
        
        if (userCurrentPage == null || userCurrentPage <= 0) {
            log.warn("用户当前页码无效，跳过剧透检查 - page: {}", userCurrentPage);
            return AuditResult.safe(output);
        }
        
        log.debug("开始输出审计 - userCurrentPage: {}, outputLength: {}", 
                userCurrentPage, output.length());
        
        // 1. 检查页码引用
        PageReferenceCheck pageCheck = checkPageReferences(output, userCurrentPage);
        if (pageCheck.hasSpoiler()) {
            log.warn("发现页码剧透 - maxPage: {}, userPage: {}, output: {}", 
                    pageCheck.getMaxPage(), userCurrentPage, 
                    output.substring(0, Math.min(100, output.length())));
            return AuditResult.spoilerDetected(
                    generateSpoilerWarning(pageCheck.getMaxPage(), userCurrentPage),
                    pageCheck.getMaxPage()
            );
        }
        
        // 2. 检查剧透关键词（辅助检查）
        SpoilerKeywordCheck keywordCheck = checkSpoilerKeywords(output, userCurrentPage);
        if (keywordCheck.hasSuspicion()) {
            log.info("发现剧透嫌疑 - keywords: {}, userPage: {}", 
                    keywordCheck.getKeywords(), userCurrentPage);
            // 不直接拦截，仅记录日志
        }
        
        // 3. 检查输出长度（过长的回答可能包含剧透）
        if (output.length() > 1000) {
            log.info("输出内容过长，可能包含剧透 - length: {}", output.length());
            // 可以考虑截断或要求简化
        }
        
        log.debug("输出审计通过 - userCurrentPage: {}", userCurrentPage);
        return AuditResult.safe(output);
    }
    
    /**
     * 检查页码引用
     */
    private PageReferenceCheck checkPageReferences(String output, Integer userCurrentPage) {
        Matcher matcher = PAGE_REF_PATTERN.matcher(output);
        int maxPage = 0;
        
        while (matcher.find()) {
            String pageStr = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
            try {
                int pageNum = Integer.parseInt(pageStr);
                maxPage = Math.max(maxPage, pageNum);
                
                log.debug("发现页码引用 - page: {}, position: {}", pageNum, matcher.start());
            } catch (NumberFormatException e) {
                log.warn("页码解析失败 - pageStr: {}", pageStr);
            }
        }
        
        boolean hasSpoiler = maxPage > userCurrentPage;
        return new PageReferenceCheck(maxPage, hasSpoiler);
    }
    
    /**
     * 检查剧透关键词
     */
    private SpoilerKeywordCheck checkSpoilerKeywords(String output, Integer userCurrentPage) {
        Matcher matcher = SPOILER_KEYWORD_PATTERN.matcher(output);
        StringBuilder keywords = new StringBuilder();
        boolean hasSuspicion = false;
        
        while (matcher.find()) {
            String keyword = matcher.group();
            if (keywords.length() > 0) {
                keywords.append(", ");
            }
            keywords.append(keyword);
            hasSuspicion = true;
            
            log.debug("发现剧透关键词 - keyword: {}, position: {}", keyword, matcher.start());
        }
        
        return new SpoilerKeywordCheck(keywords.toString(), hasSuspicion);
    }
    
    /**
     * 生成剧透警告消息
     */
    private String generateSpoilerWarning(int spoilerPage, int userCurrentPage) {
        return String.format(
                "⚠️ 哎呀，这部分涉及到第 %d 页以后的内容呢！\n" +
                "你目前读到第 %d 页，建议先享受阅读过程，读到相关章节我们再深入讨论哦～\n" +
                "（小提示：精彩的反转值得等待！✨）",
                spoilerPage, userCurrentPage
        );
    }
    
    /**
     * 流式输出审计
     * 用于SSE流式输出的实时审计
     */
    public StreamAuditResult auditStreamChunk(String chunk, Integer userCurrentPage, 
                                             StreamAuditState state) {
        if (chunk == null || chunk.isEmpty()) {
            return StreamAuditResult.continueChunk(chunk, state);
        }
        
        // 更新累积的文本
        String accumulatedText = state.getAccumulatedText() + chunk;
        state.setAccumulatedText(accumulatedText);
        
        // 检查页码引用
        PageReferenceCheck pageCheck = checkPageReferences(accumulatedText, userCurrentPage);
        
        if (pageCheck.hasSpoiler()) {
            log.warn("流式输出中发现剧透 - maxPage: {}, userPage: {}", 
                    pageCheck.getMaxPage(), userCurrentPage);
            
            String warning = generateSpoilerWarning(pageCheck.getMaxPage(), userCurrentPage);
            state.setSpoilerDetected(true);
            
            return StreamAuditResult.spoilerChunk(warning, state);
        }
        
        // 检查是否累积了足够的文本进行关键词检查
        if (accumulatedText.length() > 200) {
            SpoilerKeywordCheck keywordCheck = checkSpoilerKeywords(accumulatedText, userCurrentPage);
            if (keywordCheck.hasSuspicion()) {
                log.info("流式输出中发现剧透嫌疑");
                state.setSuspicionLevel(state.getSuspicionLevel() + 1);
            }
            
            // 定期清理累积文本，防止内存增长
            if (accumulatedText.length() > 1000) {
                state.setAccumulatedText(accumulatedText.substring(accumulatedText.length() - 500));
            }
        }
        
        return StreamAuditResult.continueChunk(chunk, state);
    }
    
    /**
     * 页码引用检查结果
     */
    private static class PageReferenceCheck {
        private final int maxPage;
        private final boolean hasSpoiler;
        
        public PageReferenceCheck(int maxPage, boolean hasSpoiler) {
            this.maxPage = maxPage;
            this.hasSpoiler = hasSpoiler;
        }
        
        public int getMaxPage() { return maxPage; }
        public boolean hasSpoiler() { return hasSpoiler; }
    }
    
    /**
     * 剧透关键词检查结果
     */
    private static class SpoilerKeywordCheck {
        private final String keywords;
        private final boolean hasSuspicion;
        
        public SpoilerKeywordCheck(String keywords, boolean hasSuspicion) {
            this.keywords = keywords;
            this.hasSuspicion = hasSuspicion;
        }
        
        public String getKeywords() { return keywords; }
        public boolean hasSuspicion() { return hasSuspicion; }
    }
    
    /**
     * 审计结果
     */
    public static class AuditResult {
        private final boolean safe;
        private final String content;
        private final boolean spoilerDetected;
        private final Integer spoilerPage;
        private final String warning;
        
        private AuditResult(boolean safe, String content, boolean spoilerDetected, 
                          Integer spoilerPage, String warning) {
            this.safe = safe;
            this.content = content;
            this.spoilerDetected = spoilerDetected;
            this.spoilerPage = spoilerPage;
            this.warning = warning;
        }
        
        public static AuditResult safe(String content) {
            return new AuditResult(true, content, false, null, null);
        }
        
        public static AuditResult spoilerDetected(String warning, Integer spoilerPage) {
            return new AuditResult(false, warning, true, spoilerPage, warning);
        }
        
        public boolean isSafe() { return safe; }
        public String getContent() { return content; }
        public boolean isSpoilerDetected() { return spoilerDetected; }
        public Integer getSpoilerPage() { return spoilerPage; }
        public String getWarning() { return warning; }
    }
    
    /**
     * 流式审计结果
     */
    public static class StreamAuditResult {
        private final boolean continueStream;
        private final String chunk;
        private final StreamAuditState state;
        private final boolean spoilerDetected;
        
        private StreamAuditResult(boolean continueStream, String chunk, 
                                 StreamAuditState state, boolean spoilerDetected) {
            this.continueStream = continueStream;
            this.chunk = chunk;
            this.state = state;
            this.spoilerDetected = spoilerDetected;
        }
        
        public static StreamAuditResult continueChunk(String chunk, StreamAuditState state) {
            return new StreamAuditResult(true, chunk, state, false);
        }
        
        public static StreamAuditResult spoilerChunk(String warning, StreamAuditState state) {
            return new StreamAuditResult(false, warning, state, true);
        }
        
        public boolean shouldContinue() { return continueStream; }
        public String getChunk() { return chunk; }
        public StreamAuditState getState() { return state; }
        public boolean isSpoilerDetected() { return spoilerDetected; }
    }
    
    /**
     * 流式审计状态
     */
    public static class StreamAuditState {
        private String accumulatedText = "";
        private boolean spoilerDetected = false;
        private int suspicionLevel = 0;
        private int chunkCount = 0;
        
        public String getAccumulatedText() { return accumulatedText; }
        public void setAccumulatedText(String accumulatedText) { this.accumulatedText = accumulatedText; }
        
        public boolean isSpoilerDetected() { return spoilerDetected; }
        public void setSpoilerDetected(boolean spoilerDetected) { this.spoilerDetected = spoilerDetected; }
        
        public int getSuspicionLevel() { return suspicionLevel; }
        public void setSuspicionLevel(int suspicionLevel) { this.suspicionLevel = suspicionLevel; }
        
        public int getChunkCount() { return chunkCount; }
        public void incrementChunkCount() { this.chunkCount++; }
        
        public void reset() {
            this.accumulatedText = "";
            this.spoilerDetected = false;
            this.suspicionLevel = 0;
            this.chunkCount = 0;
        }
        
        @Override
        public String toString() {
            return String.format("StreamAuditState{chunks=%d, suspicion=%d, textLength=%d}", 
                    chunkCount, suspicionLevel, accumulatedText.length());
        }
    }
}