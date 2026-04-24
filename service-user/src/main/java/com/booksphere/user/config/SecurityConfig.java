package com.booksphere.user.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * 安全配置 — 提供 BCrypt 密码编码器
 *
 * BCrypt 特点：
 * 1. 自带随机盐值，相同密码每次加密结果不同
 * 2. 可配置强度（strength），默认 10，越大越安全
 * 3. 长度固定 60 字符
 */
@Configuration
public class SecurityConfig {

    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
