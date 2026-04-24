package com.booksphere.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.booksphere.entity.User;

/**
 * 用户 Mapper — 继承 MyBatis-Plus 的 BaseMapper
 * 自带 CRUD 方法，无需手写 SQL
 */
public interface UserMapper extends BaseMapper<User> {
}
