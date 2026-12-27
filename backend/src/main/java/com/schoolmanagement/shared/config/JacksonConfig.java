package com.schoolmanagement.shared.config;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.cfg.DateTimeFeature;

import java.util.TimeZone;

/**
 * JSON conventions: ISO-8601 dates (never epoch numbers), Dar es Salaam time zone, nulls omitted,
 * BigDecimal kept exact, unknown properties rejected so typos in requests surface as 400s.
 */
@Configuration(proxyBeanMethods = false)
public class JacksonConfig {

    @Bean
    JsonMapperBuilderCustomizer schoolJsonCustomizer() {
        return builder -> builder
                .defaultTimeZone(TimeZone.getTimeZone(ClockConfig.SCHOOL_ZONE))
                .disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
                .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
                .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .changeDefaultPropertyInclusion(incl -> incl.withValueInclusion(JsonInclude.Include.NON_NULL));
    }
}
