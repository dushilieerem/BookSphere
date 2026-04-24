package com.booksphere.content;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.booksphere.content.mapper") // 扫描 Mapper 接口
public class ContentApplication {
    
    public static void main(String[] args) {
        SpringApplication.run(ContentApplication.class, args);
        System.out.println("====== Service-Content 内容微服务启动成功 ======");
    }
}