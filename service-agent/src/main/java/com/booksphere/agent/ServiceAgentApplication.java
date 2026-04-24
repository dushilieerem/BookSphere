package com.booksphere.agent;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * BookMate 虚拟书友 Agent 主应用
 * 基于事件驱动的主动式伴读智能体
 */
@SpringBootApplication
@EnableDiscoveryClient
public class ServiceAgentApplication {
    public static void main(String[] args) {
        SpringApplication.run(ServiceAgentApplication.class, args);
    }
}