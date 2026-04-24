package com.booksphere.user;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.booksphere.user.mapper")
public class UserApplication {
    
    public static void main(String[] args) {
        SpringApplication.run(UserApplication.class, args);
        System.out.println("===========================================");
        System.out.println("  BookSphere 用户服务启动成功 (端口: 8083)");
        System.out.println("===========================================");
    }
}
