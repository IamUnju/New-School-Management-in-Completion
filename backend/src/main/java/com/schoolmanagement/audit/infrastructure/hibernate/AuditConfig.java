package com.schoolmanagement.audit.infrastructure.hibernate;

import com.schoolmanagement.audit.application.port.AuditWriter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
class AuditConfig {

    @Bean
    AuditWriter auditWriter(JsonMapper jsonMapper) {
        return new AuditWriter(jsonMapper);
    }
}
