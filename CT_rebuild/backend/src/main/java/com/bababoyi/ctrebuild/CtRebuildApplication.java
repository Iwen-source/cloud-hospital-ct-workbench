package com.bababoyi.ctrebuild;

import com.bababoyi.ctrebuild.ai.AiProperties;
import com.bababoyi.ctrebuild.auth.CtAuthProperties;
import com.bababoyi.ctrebuild.config.CtProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({CtProperties.class, AiProperties.class, CtAuthProperties.class})
public class CtRebuildApplication {
    public static void main(String[] args) {
        SpringApplication.run(CtRebuildApplication.class, args);
    }
}
