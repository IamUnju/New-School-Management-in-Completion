package com.schoolmanagement.shared.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.async")
public record AsyncProperties(int corePoolSize, int maxPoolSize, int queueCapacity) {

    public AsyncProperties {
        corePoolSize = corePoolSize <= 0 ? 4 : corePoolSize;
        maxPoolSize = Math.max(maxPoolSize <= 0 ? 8 : maxPoolSize, corePoolSize);
        queueCapacity = queueCapacity <= 0 ? 200 : queueCapacity;
    }
}
