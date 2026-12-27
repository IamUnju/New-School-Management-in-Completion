package com.schoolmanagement.shared.config;

import com.schoolmanagement.shared.domain.SchoolTime;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/** Single injectable clock in Africa/Dar_es_Salaam so business logic is testable with fixed clocks. */
@Configuration(proxyBeanMethods = false)
public class ClockConfig {

    public static final ZoneId SCHOOL_ZONE = SchoolTime.ZONE;

    @Bean
    Clock clock() {
        return Clock.system(SCHOOL_ZONE);
    }
}
