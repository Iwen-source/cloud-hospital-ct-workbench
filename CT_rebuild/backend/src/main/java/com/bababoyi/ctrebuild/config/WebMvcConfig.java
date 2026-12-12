package com.bababoyi.ctrebuild.config;

import com.bababoyi.ctrebuild.auth.CtAuthInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {
    private final CtAuthInterceptor authInterceptor;

    public WebMvcConfig(CtAuthInterceptor authInterceptor) {
        this.authInterceptor = authInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor)
            .addPathPatterns("/api/**")
            .excludePathPatterns("/api/health", "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**");
    }
}
