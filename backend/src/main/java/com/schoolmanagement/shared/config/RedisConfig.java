package com.schoolmanagement.shared.config;

import org.springframework.boot.cache.autoconfigure.RedisCacheManagerBuilderCustomizer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

import java.time.Duration;

/**
 * Redis-backed Spring Cache with JSON values. Named caches with their own TTL:
 * {@code dashboards} (short, Phase 8) and {@code reference-data} (long-lived lookups).
 * Keys of school-owned data must include the school id.
 */
@Configuration(proxyBeanMethods = false)
@EnableCaching
public class RedisConfig {

    public static final String CACHE_DASHBOARDS = "dashboards";
    public static final String CACHE_REFERENCE_DATA = "reference-data";
    public static final String CACHE_PERMISSIONS = "permissions";

    @Bean
    RedisCacheConfiguration redisCacheConfiguration() {
        return RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(Duration.ofMinutes(10))
                .prefixCacheNameWith("sms:cache:")
                .disableCachingNullValues()
                .serializeKeysWith(RedisSerializationContext.SerializationPair.fromSerializer(new StringRedisSerializer()))
                .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(
                        GenericJacksonJsonRedisSerializer.builder()
                                .enableDefaultTyping(BasicPolymorphicTypeValidator.builder()
                                        .allowIfSubType("com.schoolmanagement.")
                                        .allowIfSubType("java.")
                                        .build())
                                .build()));
    }

    @Bean
    RedisCacheManagerBuilderCustomizer namedCaches(RedisCacheConfiguration base) {
        return builder -> builder
                .withCacheConfiguration(CACHE_DASHBOARDS, base.entryTtl(Duration.ofMinutes(2)))
                .withCacheConfiguration(CACHE_REFERENCE_DATA, base.entryTtl(Duration.ofHours(6)))
                .withCacheConfiguration(CACHE_PERMISSIONS, base.entryTtl(Duration.ofMinutes(15)));
    }
}
