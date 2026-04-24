package com.booksphere.content.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.booksphere.content.mapper.PostMapper;
import com.booksphere.content.service.PostService;
import com.booksphere.entity.Post;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class PostServiceImpl extends ServiceImpl<PostMapper, Post> implements PostService {

    @Autowired
    private ChatModel chatModel;

    @Override
    public String generateAiReview(String bookTitle, String userDraft, String style) {
        // 构造 Prompt，这就是 AI 的“指令”
        String promptText = String.format(
            "你是一个极具个性的文学创作者。请根据以下信息，模仿【%s】的文风扩写一段关于《%s》的书评。\n" +
            "用户初稿（感悟）：%s\n" +
            "要求：\n" +
            "1. 核心观点要忠于用户初稿。\n" +
            "2. 字数控制在 200 字左右。\n" +
            "3. 语气要符合指定的文风特征，不要使用过于死板的 AI 词汇。",
            style, bookTitle, userDraft
        );

        // 调用大模型
        return chatModel.call(new Prompt(promptText)).getResult().getOutput().getContent();
    }
}