package com.booksphere;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@MapperScan("com.booksphere.mapper")
@EnableAsync
public class ServiceBookApplication {
    // 就是下面这一行，必须一字不差
    public static void main(String[] args) {
        SpringApplication.run(ServiceBookApplication.class, args);
        System.out.println("====== Service-Book 启动成功 ======");
    }
}