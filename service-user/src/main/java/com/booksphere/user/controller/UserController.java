package com.booksphere.user.controller;

import com.booksphere.result.Result;
import com.booksphere.user.dto.UserLoginDTO;
import com.booksphere.user.dto.UserRegisterDTO;
import com.booksphere.user.service.UserService;
import com.booksphere.user.vo.UserLoginVO;
import com.booksphere.user.vo.UserProfileVO;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

/**
 * 用户控制器
 */
@Slf4j
@RestController
@RequestMapping("/user")
public class UserController {

    @Autowired
    private UserService userService;

    /**
     * 用户注册
     * POST /user/register
     * 白名单路径，无需 Token
     */
    @PostMapping("/register")
    public Result<UserLoginVO> register(@Valid @RequestBody UserRegisterDTO dto) {
        try {
            UserLoginVO vo = userService.register(dto);
            return Result.success(vo);
        } catch (Exception e) {
            log.warn("❌ 注册失败: {}", e.getMessage());
            return Result.error(e.getMessage());
        }
    }

    /**
     * 用户登录
     * POST /user/login
     * 白名单路径，无需 Token
     */
    @PostMapping("/login")
    public Result<UserLoginVO> login(@Valid @RequestBody UserLoginDTO dto) {
        try {
            UserLoginVO vo = userService.login(dto);
            return Result.success(vo);
        } catch (Exception e) {
            log.warn("❌ 登录失败: {}", e.getMessage());
            return Result.error(e.getMessage());
        }
    }

    /**
     * 获取个人信息
     * GET /user/profile
     * 需要 Token，userId 从网关透传的 X-User-Id Header 获取
     */
    @GetMapping("/profile")
    public Result<UserProfileVO> profile(@RequestHeader("X-User-Id") Long userId) {
        try {
            UserProfileVO vo = userService.getProfile(userId);
            return Result.success(vo);
        } catch (Exception e) {
            log.warn("❌ 获取用户信息失败: {}", e.getMessage());
            return Result.error(e.getMessage());
        }
    }
}
