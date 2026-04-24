package com.booksphere.controller;

import com.booksphere.entity.Book;
import com.booksphere.result.Result;
import com.booksphere.service.BookParseService;
import com.booksphere.service.BookService;

import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.http.Method;
import reactor.core.publisher.Flux;
import lombok.extern.slf4j.Slf4j; // 🌟 必须有这一行
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
// 👇 就是这四个包之前漏掉了 .annotation，现在补上了！
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.MediaType;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/book")
public class BookController {

    @Autowired
    private MinioClient minioClient;
    @Autowired
    private BookService bookService;

    @Value("${minio.bucket-name}")
    private String bucketName;
    @Autowired
    private BookParseService bookParseService;
    @DeleteMapping("/{id}")
public Result<String> deleteBook(@PathVariable Long id) {
    boolean success = bookService.removeBookComplete(id);
    return success ? Result.success("书籍已彻底删除") : Result.error("书籍不存在");
}

    /**
     * 获取 MinIO 文件上传的预签名 URL
     */
    @GetMapping("/upload-url")
    public Result<String> getUploadUrl(@RequestParam("fileName") String fileName) {
        try {
            // 👇 核心修复：生成一个带有 UUID 的唯一文件名，防止重名覆盖
            String uniqueFileName = UUID.randomUUID().toString().replace("-", "") + "_" + fileName;

            // 生成一个 15 分钟内有效的文件上传直连 URL
            String url = minioClient.getPresignedObjectUrl(
                    GetPresignedObjectUrlArgs.builder()
                            .method(Method.PUT)
                            .bucket(bucketName)
                            .object(uniqueFileName) // 👈 这里换成了加了 UUID 的新文件名
                            .expiry(15, TimeUnit.MINUTES)
                            .build()
            );
            return Result.success(url);
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("获取上传链接失败: " + e.getMessage());
        }
    }
@GetMapping(value = "/{id}/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
public Flux<String> chatStream(@PathVariable Long id, @RequestParam String question) {
    return bookService.chatWithBookStream(id, question);
}
   /**
     * 2. 保存书籍信息（适配新字段）
     */
    @PostMapping("/add")
    public Result<String> addBook(@RequestBody Book book) {
        try {
            // 默认设置为待解析状态
            book.setParseStatus(0);
            // 保存到 t_book 表
            bookService.save(book);
            // 2. 触发后台异步解析任务 (把书籍ID和文件地址传进去)
        bookParseService.parseAndSummarize(book.getId(), book.getFileUrl());
        return Result.success("书籍信息保存成功，后台正在努力解析中！");
        } catch (Exception e) {
            return Result.error("入库失败: " + e.getMessage());
        }
    }
    @PostMapping("/upload")
public Result<String> uploadFile(@RequestParam("file") MultipartFile file) {
    try {
        // 1. 生成唯一文件名，防止中文乱码和重复
        String originalName = file.getOriginalFilename();
        String suffix = originalName.substring(originalName.lastIndexOf("."));
        String uniqueName = UUID.randomUUID().toString() + suffix;

        // 2. 直接流式上传到 MinIO
        minioClient.putObject(
            PutObjectArgs.builder()
                .bucket("booksphere-files")
                .object(uniqueName)
                .stream(file.getInputStream(), file.getSize(), -1)
                .contentType(file.getContentType())
                .build()
        );

        // 3. 返回文件在 MinIO 的访问地址（或者仅返回文件名）
        String fileUrl = "http://127.0.0.1:9000/booksphere-files/" + uniqueName;
        return Result.success(fileUrl);
    } catch (Exception e) {
        e.printStackTrace();
        return Result.error("文件上传失败");
    }
}
    @GetMapping("/list")
    public Result<java.util.List<Book>> listBooks() {
        try {
            // bookService.list() 是 MyBatis-Plus 自带的方法，等同于 SELECT * FROM book
            java.util.List<Book> books = bookService.list();
            return Result.success(books);
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("获取书架列表失败: " + e.getMessage());
        }
    }
}