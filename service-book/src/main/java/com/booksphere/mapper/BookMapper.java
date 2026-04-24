package com.booksphere.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.booksphere.entity.Book;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface BookMapper extends BaseMapper<Book> {
    // 基础的增删改查已经由 BaseMapper 提供，这里留空即可
}