package com.neusoft.controller;

import com.neusoft.common.Result;
import com.neusoft.service.TokenBlacklistService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/auth-service")
public class LogoutController {

    @Autowired
    private TokenBlacklistService tokenBlacklistService;

    @Value("${jwt.header:Authorization}")
    private String header;

    @Value("${jwt.prefix:Bearer }")
    private String prefix;

    @Value("${jwt.expiration:86400000}")
    private long expiration;

    @PostMapping("/logout")
    public Result<Map<String, Object>> logout(HttpServletRequest request) {
        String authHeader = request.getHeader(header);
        if (authHeader != null && authHeader.startsWith(prefix)) {
            String token = authHeader.substring(prefix.length());
            tokenBlacklistService.logout(token, expiration);
        }

        Map<String, Object> data = new HashMap<>();
        data.put("message", "登出成功");
        return Result.success(data);
    }
}
