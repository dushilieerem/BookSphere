package com.booksphere.service;

/**
 * 书籍解析服务接口
 */
public interface BookParseService {
    
    /**
     * 异步解析书籍并生成摘要
     * @param bookId 书籍ID
     * @param fileUrl 文件的直连下载地址
     */
    void parseAndSummarize(Long bookId, String fileUrl);
    
}