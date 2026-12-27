package com.schoolmanagement.shared.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.boot.info.BuildProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Map;

/** Public liveness ping for the frontend and load balancers. Detailed health is under /actuator/health. */
@RestController
@RequestMapping("/api/v1/system")
@Tag(name = "System")
public class HealthController {

    private final ObjectProvider<BuildProperties> buildProperties;

    public HealthController(ObjectProvider<BuildProperties> buildProperties) {
        this.buildProperties = buildProperties;
    }

    @GetMapping("/ping")
    @Operation(summary = "Lightweight liveness check")
    public ApiResponse<Map<String, Object>> ping() {
        BuildProperties build = buildProperties.getIfAvailable();
        return ApiResponse.of(Map.of(
                "status", "UP",
                "version", build != null ? build.getVersion() : "dev",
                "serverTime", OffsetDateTime.now(ZoneId.of("Africa/Dar_es_Salaam")).toString()));
    }
}
