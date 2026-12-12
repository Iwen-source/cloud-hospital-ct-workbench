package com.neusoft.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.neusoft.common.Result;
import com.neusoft.entity.Department;
import com.neusoft.mapper.DepartmentMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/auth-service")
public class DepartmentController {

    @Autowired
    private DepartmentMapper departmentMapper;

    @Autowired
    private StringRedisTemplate redisTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private static final String CACHE_KEY = "cache:departments:list";
    private static final long CACHE_TTL = 30; // 缓存30分钟

    @GetMapping("/dept/list")
    public Result<List<Department>> listDepartments() {
        try {
            // 1. 先从 Redis 读取
            String json = redisTemplate.opsForValue().get(CACHE_KEY);
            if (json != null) {
                List<Department> cached = objectMapper.readValue(json, new TypeReference<List<Department>>() {});
                return Result.success(cached);
            }
        } catch (Exception e) {
            // Redis 读取失败，降级查数据库
        }

        // 2. 查数据库
        List<Department> departments = departmentMapper.selectList(null);

        try {
            // 3. 写入 Redis 缓存
            String json = objectMapper.writeValueAsString(departments);
            redisTemplate.opsForValue().set(CACHE_KEY, json, CACHE_TTL, TimeUnit.MINUTES);
        } catch (Exception e) {
            // Redis 写入失败，忽略
        }

        return Result.success(departments);
    }
}
