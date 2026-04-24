package com.booksphere.content.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.booksphere.entity.Post;

public interface PostService extends IService<Post> {
    /**
     * 调用 AI 根据文风扩写书评
     * @param bookTitle 书名
     * @param userDraft 用户初稿/感悟
     * @param style 文风类型（如：鲁迅、王小波、知乎）
     * @return AI 生成的内容
     */
    String generateAiReview(String bookTitle, String userDraft, String style);
}