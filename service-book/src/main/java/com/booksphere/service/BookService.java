package com.booksphere.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.booksphere.entity.Book;
import reactor.core.publisher.Flux;

public interface BookService extends IService<Book> {
    // 确保这里返回的是 Flux<String>
    Flux<String> chatWithBookStream(Long bookId, String question);
    
    // 如果你还想保留非流式接口，请确保签名一致
    String chatWithBook(Long bookId, String question);
    boolean removeBookComplete(Long id);
}