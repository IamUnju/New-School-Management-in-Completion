package com.schoolmanagement.shared.config;

import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskDecorator;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.UUID;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * Bounded executor for @Async work and Spring Modulith asynchronous event listeners.
 * When the queue is full the caller runs the task (back-pressure instead of dropping work).
 * Tenant and security context are propagated to the worker thread.
 */
@Configuration(proxyBeanMethods = false)
@EnableAsync
public class AsyncConfig {

    @Bean(name = {"applicationTaskExecutor", "taskExecutor"})
    ThreadPoolTaskExecutor applicationTaskExecutor(AsyncProperties properties) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix("sms-async-");
        executor.setCorePoolSize(properties.corePoolSize());
        executor.setMaxPoolSize(properties.maxPoolSize());
        executor.setQueueCapacity(properties.queueCapacity());
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setTaskDecorator(contextPropagatingDecorator());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }

    static TaskDecorator contextPropagatingDecorator() {
        return runnable -> {
            UUID schoolId = TenantContext.currentSchoolId().orElse(null);
            SecurityContext securityContext = SecurityContextHolder.getContext();
            return () -> {
                UUID previousSchool = TenantContext.currentSchoolId().orElse(null);
                SecurityContext previousSecurity = SecurityContextHolder.getContext();
                try {
                    TenantContext.setSchoolId(schoolId);
                    SecurityContextHolder.setContext(securityContext);
                    runnable.run();
                } finally {
                    TenantContext.setSchoolId(previousSchool);
                    SecurityContextHolder.setContext(previousSecurity);
                }
            };
        };
    }
}
