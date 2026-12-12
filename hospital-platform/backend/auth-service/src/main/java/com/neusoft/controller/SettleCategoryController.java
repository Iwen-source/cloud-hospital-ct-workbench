package com.neusoft.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.neusoft.common.Result;
import com.neusoft.service.SettleCategoryService;
import com.neusoft.vo.SettleCategoryVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/auth-service")
public class SettleCategoryController {

    @Autowired
    private SettleCategoryService settleCategoryService;

    @Autowired
    private StringRedisTemplate redisTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private static final String CACHE_KEY = "cache:settleCategories:list";
    private static final long CACHE_TTL = 30;

    @GetMapping("/settle-category/list")
    public Result<List<SettleCategoryVO>> list() {
        try {
            String json = redisTemplate.opsForValue().get(CACHE_KEY);
            if (json != null) {
                List<SettleCategoryVO> cached = objectMapper.readValue(json, new TypeReference<List<SettleCategoryVO>>() {});
                return Result.success(cached);
            }
        } catch (Exception e) {
            // Redis 读取失败，降级查数据库
        }

        List<SettleCategoryVO> list = settleCategoryService.listAll();

        try {
            String json = objectMapper.writeValueAsString(list);
            redisTemplate.opsForValue().set(CACHE_KEY, json, CACHE_TTL, TimeUnit.MINUTES);
        } catch (Exception e) {
            // Redis 写入失败，忽略
        }

        return Result.success(list);
    }
}
