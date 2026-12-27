package com.schoolmanagement.shared.config;

import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.redis.spring.RedisLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Scheduled jobs with Redis-backed ShedLock so each job runs on exactly one instance.
 * Every job method must carry {@code @SchedulerLock(name = "...")}.
 * Disable with {@code app.scheduling.enabled=false} (used by tests).
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "app.scheduling", name = "enabled", havingValue = "true", matchIfMissing = true)
@EnableScheduling
@EnableSchedulerLock(defaultLockAtMostFor = "${app.scheduling.default-lock-at-most-for:PT10M}")
public class SchedulerConfig {

    @Bean
    LockProvider lockProvider(RedisConnectionFactory connectionFactory, SchedulingProperties properties) {
        return new RedisLockProvider(connectionFactory, properties.lockEnvironment(), "sms:shedlock");
    }
}
