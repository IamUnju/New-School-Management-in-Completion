package com.schoolmanagement.identity.infrastructure.adapter;

import com.schoolmanagement.identity.application.port.AttemptLimiter;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/** Fixed-window counters: INCR, with the expiry set when the window starts. */
@Component
class RedisAttemptLimiter implements AttemptLimiter {

    private static final String PREFIX = "sms:limit:";

    private final StringRedisTemplate redis;

    RedisAttemptLimiter(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public long increment(String key, Duration window) {
        String redisKey = PREFIX + key;
        Long value = redis.opsForValue().increment(redisKey);
        if (value != null && value == 1L) {
            redis.expire(redisKey, window);
        }
        return value == null ? 0 : value;
    }

    @Override
    public long count(String key) {
        String value = redis.opsForValue().get(PREFIX + key);
        return value == null ? 0 : Long.parseLong(value);
    }

    @Override
    public void reset(String key) {
        redis.delete(PREFIX + key);
    }

    @Override
    public boolean acquireCooldown(String key, Duration cooldown) {
        Boolean set = redis.opsForValue().setIfAbsent(PREFIX + key, "1", cooldown);
        return Boolean.TRUE.equals(set);
    }
}
