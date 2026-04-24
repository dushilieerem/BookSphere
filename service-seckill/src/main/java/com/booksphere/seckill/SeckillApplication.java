package com.booksphere.seckill;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 秒杀服务启动类
 */
@SpringBootApplication
@MapperScan("com.booksphere.seckill.mapper")
@EnableScheduling
public class SeckillApplication {
    
    public static void main(String[] args) {
        SpringApplication.run(SeckillApplication.class, args);
        System.out.println("===========================================");
        System.out.println("  BookSphere 秒杀服务启动成功 (端口: 8084)");
        System.out.println("===========================================");
    }
}