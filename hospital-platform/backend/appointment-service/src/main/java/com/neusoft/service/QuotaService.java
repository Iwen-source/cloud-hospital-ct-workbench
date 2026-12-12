package com.neusoft.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class QuotaService {

    @Autowired
    private StringRedisTemplate redisTemplate;

    private static final String QUOTA_PREFIX = "schedule:quota:";

    /**
     * 初始化号源（排班创建时调用）
     */
    public void initQuota(Long scheduleId, int totalQuota) {
        String key = QUOTA_PREFIX + scheduleId;
        redisTemplate.opsForValue().set(key, String.valueOf(totalQuota));
        log.info("初始化号源: scheduleId={}, totalQuota={}", scheduleId, totalQuota);
    }

    /**
     * 原子扣减号源（挂号时调用）
     * @return true=扣减成功, false=号源不足
     */
    public boolean deductQuota(Long scheduleId) {
        String key = QUOTA_PREFIX + scheduleId;
        Long remaining = redisTemplate.opsForValue().decrement(key);

        if (remaining == null) {
            log.warn("号源记录不存在: scheduleId={}", scheduleId);
            return false;
        }

        if (remaining < 0) {
            redisTemplate.opsForValue().increment(key);
            log.warn("号源不足: scheduleId={}, remaining={}", scheduleId, remaining);
            return false;
        }

        log.info("号源扣减成功: scheduleId={}, remaining={}", scheduleId, remaining);
        return true;
    }

    /**
     * 释放号源（取消挂号时调用）
     */
    public void releaseQuota(Long scheduleId) {
        String key = QUOTA_PREFIX + scheduleId;
        redisTemplate.opsForValue().increment(key);
        log.info("号源已释放: scheduleId={}", scheduleId);
    }

    /**
     * 按数据库最新值同步缓存号源
     */
    public void syncQuota(Long scheduleId, int remainQuota) {
        String key = QUOTA_PREFIX + scheduleId;
        redisTemplate.opsForValue().set(key, String.valueOf(Math.max(remainQuota, 0)));
        log.info("号源缓存已同步: scheduleId={}, remainQuota={}", scheduleId, remainQuota);
    }

    /**
     * 查询剩余号源
     */
    public int getRemainingQuota(Long scheduleId) {
        String key = QUOTA_PREFIX + scheduleId;
        String value = redisTemplate.opsForValue().get(key);
        if (value == null) {
            return -1;
        }
        return Integer.parseInt(value);
    }
}
