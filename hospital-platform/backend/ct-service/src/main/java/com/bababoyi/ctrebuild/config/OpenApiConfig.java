package com.bababoyi.ctrebuild.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI ctOpenApi() {
        return new OpenAPI()
            .info(new Info()
                .title("CT Rebuild API")
                .version("0.1.0")
                .description("CQ500 metadata and workstation configuration API"));
    }
}
