package com.neusoft;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 认证服务启动类
 */
@SpringBootApplication
@MapperScan("com.neusoft.mapper")
public class AuthServiceApplication {
    
    public static void main(String[] args) {
        SpringApplication.run(AuthServiceApplication.class, args);
        System.out.println("===========================================");
        System.out.println("   认证服务启动成功！");
        System.out.println("   端口: 8089");
        System.out.println("===========================================");
    }
}
