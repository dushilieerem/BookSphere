package com.booksphere.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.booksphere.entity.ChatHistory;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ChatHistoryMapper extends BaseMapper<ChatHistory> {
}