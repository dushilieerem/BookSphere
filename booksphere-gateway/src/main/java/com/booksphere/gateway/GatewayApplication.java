package com.booksphere.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration; // 导入
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;

import com.booksphere.common.util.JwtUtils;

// 显式排除数据库自动配置
@SpringBootApplication(exclude = {
    DataSourceAutoConfiguration.class, 
    HibernateJpaAutoConfiguration.class
})
public class GatewayApplication {
    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
        System.out.println("===========================================");
        System.out.println("  BookSphere 网关启动成功 (端口: 8080)");
        System.out.println("===========================================");
        String token = JwtUtils.createToken(
    42L,                    // userId
    "test_user",            // username
    "booksphere-very-secret-key-1234567890-abcdefg",  // secret
    86400000L               // 过期时间
);
System.out.println(token);
    }
}