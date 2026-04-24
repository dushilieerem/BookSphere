package com.booksphere.readingpartner.tool;

import com.booksphere.readingpartner.context.UserContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 进度感知读取工具
 * 实时查询MySQL t_user_book_status表的current_read_page字段
 * 获取当前用户的精确阅读进度
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProgressAwareTool implements AgentTool {
    
    private final ObjectMapper objectMapper;
    private final JdbcTemplate jdbcTemplate;
    
    @Override
    public String getName() {
        return "progress_aware_reader";
    }
    
    @Override
    public String getDescription() {
        return "进度感知读取工具，用于获取用户的当前阅读进度、阅读统计和阅读习惯分析。";
    }
    
    @Override
    public JsonNode getParametersSchema() {
        ObjectNode schema = objectMapper.createObjectNode();
        schema.put("type", "object");
        
        ObjectNode properties = objectMapper.createObjectNode();
        
        ObjectNode bookId = objectMapper.createObjectNode();
        bookId.put("type", "integer");
        bookId.put("description", "书籍ID");
        properties.set("book_id", bookId);
        
        ObjectNode includeStats = objectMapper.createObjectNode();
        includeStats.put("type", "boolean");
        includeStats.put("description", "是否包含阅读统计");
        includeStats.put("default", true);
        properties.set("include_stats", includeStats);
        
        ObjectNode includeHabits = objectMapper.createObjectNode();
        includeHabits.put("type", "boolean");
        includeHabits.put("description", "是否包含阅读习惯分析");
        includeHabits.put("default", false);
        properties.set("include_habits", includeHabits);
        
        schema.set("properties", properties);
        schema.putArray("required").add("book_id");
        
        return schema;
    }
    
    @Override
    public ToolResult execute(Map<String, Object> parameters, ToolContext context) {
        try {
            Long bookId = ((Number) parameters.get("book_id")).longValue();
            Boolean includeStats = (Boolean) parameters.getOrDefault("include_stats", true);
            Boolean includeHabits = (Boolean) parameters.getOrDefault("include_habits", false);
            
            Long userId = context.getUserId() != null ? context.getUserId() : UserContext.requireUserId();
            
            log.info("执行进度感知读取 - userId: {}, bookId: {}", userId, bookId);
            
            // 1. 查询当前阅读进度
            ReadingProgress progress = queryReadingProgress(userId, bookId);
            
            // 2. 查询阅读统计（如果需要）
            ReadingStats stats = includeStats ? queryReadingStats(userId, bookId) : null;
            
            // 3. 分析阅读习惯（如果需要）
            ReadingHabits habits = includeHabits ? analyzeReadingHabits(userId, bookId) : null;
            
            // 4. 构建返回数据
            Map<String, Object> resultData = new HashMap<>();
            resultData.put("user_id", userId);
            resultData.put("book_id", bookId);
            resultData.put("progress", progress);
            
            if (stats != null) {
                resultData.put("stats", stats);
            }
            
            if (habits != null) {
                resultData.put("habits", habits);
            }
            
            // 5. 更新用户上下文中的当前页码
            if (progress != null && progress.getCurrentPage() != null) {
                UserContext.setCurrentPage(progress.getCurrentPage());
            }
            
            // 6. 添加元数据
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("query_time", System.currentTimeMillis());
            metadata.put("data_source", "mysql_t_user_book_status");
            
            return ToolResult.success(resultData, metadata);
            
        } catch (Exception e) {
            log.error("进度感知读取失败", e);
            return ToolResult.error("读取进度失败: " + e.getMessage());
        }
    }
    
    /**
     * 查询阅读进度
     */
    private ReadingProgress queryReadingProgress(Long userId, Long bookId) {
        String sql = """
                SELECT 
                    current_read_page,
                    total_pages,
                    reading_status,
                    last_read_time,
                    reading_duration_minutes,
                    bookmarks
                FROM t_user_book_status 
                WHERE user_id = ? AND book_id = ?
                """;
        
        try {
            return jdbcTemplate.queryForObject(sql, (rs, rowNum) -> {
                ReadingProgress progress = new ReadingProgress();
                progress.setCurrentPage(rs.getInt("current_read_page"));
                progress.setTotalPages(rs.getInt("total_pages"));
                progress.setReadingStatus(rs.getString("reading_status"));
                progress.setLastReadTime(rs.getTimestamp("last_read_time"));
                progress.setReadingDurationMinutes(rs.getInt("reading_duration_minutes"));
                
                // 计算进度百分比
                int currentPage = progress.getCurrentPage();
                int totalPages = progress.getTotalPages();
                if (totalPages > 0) {
                    double percentage = (double) currentPage / totalPages * 100;
                    progress.setProgressPercentage(Math.min(100.0, percentage));
                }
                
                // 解析书签
                String bookmarksJson = rs.getString("bookmarks");
                if (bookmarksJson != null && !bookmarksJson.isEmpty()) {
                    // 简化处理，实际应该解析JSON
                    progress.setBookmarkCount(countBookmarks(bookmarksJson));
                }
                
                return progress;
            }, userId, bookId);
        } catch (Exception e) {
            log.warn("查询阅读进度失败，使用默认值 - userId: {}, bookId: {}", userId, bookId, e);
            return createDefaultProgress();
        }
    }
    
    /**
     * 查询阅读统计
     */
    private ReadingStats queryReadingStats(Long userId, Long bookId) {
        String sql = """
                SELECT 
                    COUNT(DISTINCT book_id) as total_books_read,
                    SUM(reading_duration_minutes) as total_reading_time,
                    AVG(reading_duration_minutes) as avg_reading_time_per_book,
                    MAX(last_read_time) as last_reading_session,
                    COUNT(CASE WHEN reading_status = 'completed' THEN 1 END) as completed_books
                FROM t_user_book_status 
                WHERE user_id = ?
                """;
        
        try {
            return jdbcTemplate.queryForObject(sql, (rs, rowNum) -> {
                ReadingStats stats = new ReadingStats();
                stats.setTotalBooksRead(rs.getInt("total_books_read"));
                stats.setTotalReadingTimeMinutes(rs.getInt("total_reading_time"));
                stats.setAvgReadingTimePerBook(rs.getDouble("avg_reading_time_per_book"));
                stats.setLastReadingSession(rs.getTimestamp("last_reading_session"));
                stats.setCompletedBooks(rs.getInt("completed_books"));
                
                // 计算阅读速度（页/分钟）
                if (stats.getTotalReadingTimeMinutes() > 0) {
                    // 假设平均每本书300页
                    double totalPages = stats.getTotalBooksRead() * 300.0;
                    double pagesPerMinute = totalPages / stats.getTotalReadingTimeMinutes();
                    stats.setReadingSpeedPagesPerMinute(pagesPerMinute);
                }
                
                return stats;
            }, userId);
        } catch (Exception e) {
            log.warn("查询阅读统计失败 - userId: {}", userId, e);
            return null;
        }
    }
    
    /**
     * 分析阅读习惯
     */
    private ReadingHabits analyzeReadingHabits(Long userId, Long bookId) {
        String sql = """
                SELECT 
                    DATE(last_read_time) as read_date,
                    HOUR(last_read_time) as read_hour,
                    reading_duration_minutes,
                    current_read_page - LAG(current_read_page) OVER (ORDER BY last_read_time) as pages_read
                FROM t_user_book_status 
                WHERE user_id = ? AND book_id = ?
                ORDER BY last_read_time DESC
                LIMIT 30
                """;
        
        try {
            return jdbcTemplate.query(sql, rs -> {
                ReadingHabits habits = new ReadingHabits();
                int totalSessions = 0;
                int totalMinutes = 0;
                int totalPages = 0;
                int morningReads = 0;
                int afternoonReads = 0;
                int eveningReads = 0;
                int nightReads = 0;
                
                while (rs.next()) {
                    totalSessions++;
                    totalMinutes += rs.getInt("reading_duration_minutes");
                    
                    int pagesRead = rs.getInt("pages_read");
                    if (!rs.wasNull()) {
                        totalPages += Math.max(0, pagesRead);
                    }
                    
                    int hour = rs.getInt("read_hour");
                    if (hour >= 5 && hour < 12) {
                        morningReads++;
                    } else if (hour >= 12 && hour < 17) {
                        afternoonReads++;
                    } else if (hour >= 17 && hour < 22) {
                        eveningReads++;
                    } else {
                        nightReads++;
                    }
                }
                
                if (totalSessions > 0) {
                    habits.setTotalSessions(totalSessions);
                    habits.setAvgSessionMinutes(totalMinutes / totalSessions);
                    habits.setAvgPagesPerSession(totalPages / totalSessions);
                    
                    // 计算阅读时间段偏好
                    Map<String, Double> timePreference = new HashMap<>();
                    timePreference.put("morning", (double) morningReads / totalSessions);
                    timePreference.put("afternoon", (double) afternoonReads / totalSessions);
                    timePreference.put("evening", (double) eveningReads / totalSessions);
                    timePreference.put("night", (double) nightReads / totalSessions);
                    habits.setTimePreference(timePreference);
                    
                    // 计算阅读频率
                    if (totalSessions >= 5) {
                        double frequency = (double) totalSessions / 30; // 最近30天的平均每天阅读次数
                        habits.setReadingFrequencyPerDay(frequency);
                    }
                }
                
                return habits;
            }, userId, bookId);
        } catch (Exception e) {
            log.warn("分析阅读习惯失败 - userId: {}, bookId: {}", userId, bookId, e);
            return null;
        }
    }
    
    /**
     * 创建默认进度
     */
    private ReadingProgress createDefaultProgress() {
        ReadingProgress progress = new ReadingProgress();
        progress.setCurrentPage(1);
        progress.setTotalPages(300);
        progress.setReadingStatus("reading");
        progress.setProgressPercentage(0.33);
        return progress;
    }
    
    /**
     * 计算书签数量
     */
    private int countBookmarks(String bookmarksJson) {
        // 简化计算，实际应该解析JSON数组
        return bookmarksJson.split("\\[").length - 1;
    }
    
    /**
     * 阅读进度类
     */
    @lombok.Data
    private static class ReadingProgress {
        private Integer currentPage;
        private Integer totalPages;
        private Double progressPercentage;
        private String readingStatus; // reading, paused, completed, abandoned
        private java.sql.Timestamp lastReadTime;
        private Integer readingDurationMinutes;
        private Integer bookmarkCount;
    }
    
    /**
     * 阅读统计类
     */
    @lombok.Data
    private static class ReadingStats {
        private Integer totalBooksRead;
        private Integer totalReadingTimeMinutes;
        private Double avgReadingTimePerBook;
        private java.sql.Timestamp lastReadingSession;
        private Integer completedBooks;
        private Double readingSpeedPagesPerMinute;
    }
    
    /**
     * 阅读习惯类
     */
    @lombok.Data
    private static class ReadingHabits {
        private Integer totalSessions;
        private Integer avgSessionMinutes;
        private Integer avgPagesPerSession;
        private Map<String, Double> timePreference;
        private Double readingFrequencyPerDay;
    }
}