package com.neusoft;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@MapperScan("com.neusoft.mapper")
@EnableFeignClients(basePackages = "com.neusoft.api.feign")
public class AppointmentServiceApplication {
    
    public static void main(String[] args) {
        SpringApplication.run(AppointmentServiceApplication.class, args);
        System.out.println("===========================================");
        System.out.println("   预约服务启动成功！");
        System.out.println("   端口: 8082");
        System.out.println("===========================================");
    }
}
