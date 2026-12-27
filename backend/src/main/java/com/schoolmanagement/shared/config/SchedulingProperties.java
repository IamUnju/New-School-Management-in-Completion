package com.schoolmanagement.shared.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "app.scheduling")
public record SchedulingProperties(String lockEnvironment, Duration defaultLockAtMostFor) {

    public SchedulingProperties {
        lockEnvironment = lockEnvironment == null || lockEnvironment.isBlank() ? "default" : lockEnvironment;
        defaultLockAtMostFor = defaultLockAtMostFor == null ? Duration.ofMinutes(10) : defaultLockAtMostFor;
    }
}
