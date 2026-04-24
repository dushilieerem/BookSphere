package com.booksphere.controller;

import com.booksphere.common.util.UserContext;
import com.booksphere.dto.BookParseMessage;
import com.booksphere.entity.Book;
import com.booksphere.result.Result;
import com.booksphere.service.BookService;
import com.booksphere.service.mq.BookParseProducer;
import com.booksphere.util.RedisLockUtil;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MinioClient;
import io.minio.http.Method;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 书籍异步上传控制器
 * 实现 RocketMQ 异步解析架构
 */
@Slf4j
@RestController
@RequestMapping("/book/async")
public class BookAsyncController {
    
    @Autowired
    private MinioClient minioClient;
    
    @Autowired
    private BookService bookService;
    
    @Autowired
    private BookParseProducer bookParseProducer;
    
    @Autowired
    private RedisLockUtil redisLockUtil;
    
    @Value("${minio.bucket-name}")
    private String bucketName;
    
    /**
     * 获取预签名上传URL（前端直传MinIO）
     * GET /book/async/upload-url?fileName=xxx.pdf
     */
    @GetMapping("/upload-url")
    public Result<String> getUploadUrl(@RequestParam("fileName") String fileName) {
        try {
            // 生成唯一文件名，防止重名
            String uniqueFileName = UUID.randomUUID().toString().replace("-", "") + "_" + fileName;
            
            // 生成15分钟内有效的预签名URL
            String url = minioClient.getPresignedObjectUrl(
                    GetPresignedObjectUrlArgs.builder()
                            .method(Method.PUT)
                            .bucket(bucketName)
                            .object(uniqueFileName)
                            .expiry(15, TimeUnit.MINUTES)
                            .build()
            );
            
            log.info("📤 生成预签名上传URL - fileName: {}, uniqueName: {}", fileName, uniqueFileName);
            return Result.success(url);
            
        } catch (Exception e) {
            log.error("❌ 生成预签名URL失败: {}", e.getMessage(), e);
            return Result.error("获取上传链接失败: " + e.getMessage());
        }
    }
    
    /**
     * 异步添加书籍（RocketMQ解耦）
     * POST /book/async/add
     * 业务流程：
     * 1. 前端已通过预签名URL直传文件到MinIO
     * 2. 后端接收书籍信息，插入数据库（状态=1:解析中）
     * 3. 发送RocketMQ消息
     * 4. 立即返回成功响应
     */
    @PostMapping("/add")
    public Result<String> addBookAsync(@RequestBody Book book, @RequestHeader("X-User-Id") Long userId) {
        try {
            log.info("📝 开始异步添加书籍 - title: {}, userId: {}", book.getTitle(), userId);
            
            // 1. 验证文件URL是否有效
            if (book.getFileUrl() == null || book.getFileUrl().isEmpty()) {
                return Result.error("文件URL不能为空");
            }
            
            // 2. 设置书籍状态为"解析中"
            book.setParseStatus(1); // 1: 解析中
            book.setAiSummary("AI正在快马加鞭解析中...");
            
            // 3. 保存到数据库
            bookService.save(book);
            log.info("✅ 书籍信息入库成功 - bookId: {}, title: {}", book.getId(), book.getTitle());
            
            // 4. 构建解析消息
            BookParseMessage message = new BookParseMessage(book.getId(), book.getFileUrl(), userId);
            
            // 5. 发送RocketMQ消息
            boolean sendSuccess = bookParseProducer.sendParseMessage(message);
            if (!sendSuccess) {
                // 消息发送失败，更新状态为"解析失败"
                book.setParseStatus(3); // 3: 解析失败
                bookService.updateById(book);
                return Result.error("消息发送失败，请稍后重试");
            }
            
            // 6. 设置Redis进度
            redisLockUtil.setParseProgress(book.getId(), 0, "等待解析任务调度...", 60);
            
            log.info("🚀 异步解析任务已提交 - bookId: {}, messageId: {}", book.getId(), message.getMessageId());
            
            // 7. 立即返回成功响应
            return Result.success("文件已接收，AI正在快马加鞭解析中...稍后可在书架查看结果。");
            
        } catch (Exception e) {
            log.error("❌ 异步添加书籍失败: {}", e.getMessage(), e);
            return Result.error("添加书籍失败: " + e.getMessage());
        }
    }
    
    /**
     * 获取书籍解析进度
     * GET /book/async/progress/{bookId}
     */
    @GetMapping("/progress/{bookId}")
    public Result<String> getParseProgress(@PathVariable Long bookId) {
        try {
            String progressInfo = redisLockUtil.getParseProgress(bookId);
            if (progressInfo == null) {
                // 检查书籍状态
                Book book = bookService.getById(bookId);
                if (book == null) {
                    return Result.error("书籍不存在");
                }
                
                // 根据数据库状态返回进度
                switch (book.getParseStatus()) {
                    case 0: // 待解析
                        return Result.success("0:等待上传文件");
                    case 1: // 解析中
                        return Result.success("10:解析任务已提交，等待调度");
                    case 2: // 解析成功
                        return Result.success("100:解析完成");
                    case 3: // 解析失败
                        return Result.success("0:解析失败");
                    default:
                        return Result.success("0:未知状态");
                }
            }
            
            return Result.success(progressInfo);
            
        } catch (Exception e) {
            log.error("❌ 获取解析进度失败 - bookId: {}, error: {}", bookId, e.getMessage());
            return Result.error("获取进度失败");
        }
    }
    
    /**
     * 重新触发解析（用于失败重试）
     * POST /book/async/retry/{bookId}
     */
    @PostMapping("/retry/{bookId}")
    public Result<String> retryParse(@PathVariable Long bookId, @RequestHeader("X-User-Id") Long userId) {
        try {
            log.info("🔄 重新触发解析 - bookId: {}, userId: {}", bookId, userId);
            
            // 1. 检查书籍是否存在
            Book book = bookService.getById(bookId);
            if (book == null) {
                return Result.error("书籍不存在");
            }
            
            // 2. 检查是否正在解析中（防重复解析）
            if (redisLockUtil.isBookParsing(bookId)) {
                return Result.error("书籍正在解析中，请稍后再试");
            }
            
            // 3. 更新状态为"解析中"
            book.setParseStatus(1);
            bookService.updateById(book);
            
            // 4. 发送解析消息
            BookParseMessage message = new BookParseMessage(bookId, book.getFileUrl(), userId);
            boolean sendSuccess = bookParseProducer.sendParseMessage(message);
            
            if (!sendSuccess) {
                book.setParseStatus(3);
                bookService.updateById(book);
                return Result.error("重新触发解析失败");
            }
            
            // 5. 设置进度
            redisLockUtil.setParseProgress(bookId, 0, "重新触发解析任务...", 60);
            
            return Result.success("已重新触发解析任务，请稍后查看结果");
            
        } catch (Exception e) {
            log.error("❌ 重新触发解析失败 - bookId: {}, error: {}", bookId, e.getMessage(), e);
            return Result.error("重新触发解析失败: " + e.getMessage());
        }
    }
    
    /**
     * 批量获取进度（用于前端轮询）
     * POST /book/async/batch-progress
     * 请求体: [bookId1, bookId2, ...]
     */
    @PostMapping("/batch-progress")
    public Result<java.util.Map<Long, String>> getBatchProgress(@RequestBody java.util.List<Long> bookIds) {
        try {
            java.util.Map<Long, String> progressMap = new java.util.HashMap<>();
            
            for (Long bookId : bookIds) {
                String progressInfo = redisLockUtil.getParseProgress(bookId);
                if (progressInfo == null) {
                    // 从数据库获取状态
                    Book book = bookService.getById(bookId);
                    if (book != null) {
                        switch (book.getParseStatus()) {
                            case 0:
                                progressInfo = "0:待解析";
                                break;
                            case 1:
                                progressInfo = "10:解析中";
                                break;
                            case 2:
                                progressInfo = "100:解析完成";
                                break;
                            case 3:
                                progressInfo = "0:解析失败";
                                break;
                            default:
                                progressInfo = "0:未知";
                        }
                    } else {
                        progressInfo = "0:书籍不存在";
                    }
                }
                progressMap.put(bookId, progressInfo);
            }
            
            return Result.success(progressMap);
            
        } catch (Exception e) {
            log.error("❌ 批量获取进度失败: {}", e.getMessage(), e);
            return Result.error("获取进度失败");
        }
    }
}