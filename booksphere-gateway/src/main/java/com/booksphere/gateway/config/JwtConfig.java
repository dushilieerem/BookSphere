package com.booksphere.gateway.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * JWT 配置属性类
 * 从 application.yml 中读取 jwt.* 配置
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "jwt")
public class JwtConfig {
    /** 签名密钥（至少 32 位） */
    private String secret;

    /** Token 过期时间（毫秒） */
    private long expiration;

    /** 白名单路径（无需 Token 校验） */
    private List<String> whiteList;
}
