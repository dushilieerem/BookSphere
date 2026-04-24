package com.booksphere.user.service;

import com.booksphere.entity.User;
import com.booksphere.user.dto.UserLoginDTO;
import com.booksphere.user.dto.UserRegisterDTO;
import com.booksphere.user.vo.UserLoginVO;
import com.booksphere.user.vo.UserProfileVO;

/**
 * 用户服务接口
 */
public interface UserService {

    /**
     * 用户注册
     * @param dto 注册参数（手机号、密码、用户名）
     * @return 登录成功后的 VO（注册即登录，直接返回 Token）
     */
    UserLoginVO register(UserRegisterDTO dto);

    /**
     * 用户登录
     * @param dto 登录参数（账号、密码）
     * @return 登录成功后的 VO（Token + 用户信息）
     */
    UserLoginVO login(UserLoginDTO dto);

    /**
     * 获取个人信息
     * @param userId 用户 ID（从网关透传的 X-User-Id 获取）
     * @return 用户信息 VO
     */
    UserProfileVO getProfile(Long userId);
}
