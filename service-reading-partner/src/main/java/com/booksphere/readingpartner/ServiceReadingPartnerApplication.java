package com.booksphere.readingpartner;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * 阅读陪练Agent主应用
 * 企业级深度阅读导师系统
 */
@SpringBootApplication
@EnableDiscoveryClient
public class ServiceReadingPartnerApplication {
    public static void main(String[] args) {
        SpringApplication.run(ServiceReadingPartnerApplication.class, args);
    }
}