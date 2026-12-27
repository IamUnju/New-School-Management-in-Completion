package com.schoolmanagement.identity.infrastructure.adapter;

import com.schoolmanagement.identity.application.port.OtpStore;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

/** One Redis hash per code: {hash, attempts}, expiring with the code. */
@Component
class RedisOtpStore implements OtpStore {

    private static final String PREFIX = "sms:";

    private final StringRedisTemplate redis;

    RedisOtpStore(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public void save(String key, String codeHash, Duration ttl) {
        String redisKey = PREFIX + key;
        redis.delete(redisKey);
        redis.opsForHash().putAll(redisKey, Map.of("hash", codeHash, "attempts", "0"));
        redis.expire(redisKey, ttl);
    }

    @Override
    public Optional<StoredOtp> find(String key) {
        Map<Object, Object> values = redis.opsForHash().entries(PREFIX + key);
        if (values.isEmpty() || values.get("hash") == null) {
            return Optional.empty();
        }
        return Optional.of(new StoredOtp(values.get("hash").toString(),
                Integer.parseInt(String.valueOf(values.getOrDefault("attempts", "0")))));
    }

    @Override
    public int incrementAttempts(String key) {
        Long value = redis.opsForHash().increment(PREFIX + key, "attempts", 1);
        return value == null ? 0 : value.intValue();
    }

    @Override
    public void delete(String key) {
        redis.delete(PREFIX + key);
    }
}
