package com.schoolmanagement.shared.security;

import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Test-only endpoints used by the security tests. */
@RestController
class ProbeController {

    @GetMapping("/api/v1/test-probe/tenant")
    Map<String, String> tenant() {
        return Map.of("schoolId", TenantContext.currentSchoolId().map(Object::toString).orElse("none"),
                "user", CurrentUser.require().username());
    }

    @GetMapping("/api/v1/test-probe/finance")
    @PreAuthorize("hasAuthority('FINANCE_PAYMENT_VIEW')")
    Map<String, String> finance() {
        return Map.of("ok", "true");
    }
}
