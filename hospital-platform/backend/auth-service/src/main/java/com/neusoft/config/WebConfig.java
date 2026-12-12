package com.neusoft.config;

import com.neusoft.interceptor.AuthInterceptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web配置类 - 注册拦截器
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {
    
    @Autowired
    private AuthInterceptor authInterceptor;
    
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 注册认证拦截器，排除登录注册接口、内部调用接口和公共查询接口
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(
                        "/auth-service/patient/register",
                        "/auth-service/patient/login",
                        "/auth-service/doctor/register",
                        "/auth-service/doctor/login",
                        "/auth-service/admin/login",
                        "/auth-service/cashier/login",
                        "/auth-service/internal/**",
                        "/auth-service/dept/list",
                        "/auth-service/settle-category/list"
                );
    }
}
