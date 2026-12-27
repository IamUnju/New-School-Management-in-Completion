package com.schoolmanagement.shared.security;

import com.schoolmanagement.shared.security.jwt.JwtTokenService;
import com.schoolmanagement.shared.security.tenant.TenantResolutionFilter;
import com.schoolmanagement.support.IntegrationTest;
import com.schoolmanagement.support.TestTokens;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class SecurityIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JwtTokenService tokens;

    @Test
    void publicEndpointsNeedNoToken() throws Exception {
        mvc.perform(get("/api/v1/system/ping"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("UP"));
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }

    @Test
    void protectedEndpointsReturnProblemJson401WithoutToken() throws Exception {
        mvc.perform(get("/api/v1/test-probe/tenant"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "application/problem+json"));
        mvc.perform(get("/api/v1/test-probe/tenant").header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tenantComesFromTheToken() throws Exception {
        UUID school = UUID.randomUUID();
        mvc.perform(get("/api/v1/test-probe/tenant")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.bearer(tokens, school)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.schoolId").value(school.toString()));
    }

    @Test
    void ordinaryUserCannotSwitchSchool() throws Exception {
        mvc.perform(get("/api/v1/test-probe/tenant")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.bearer(tokens, UUID.randomUUID()))
                        .header(TenantResolutionFilter.SCHOOL_HEADER, UUID.randomUUID().toString()))
                .andExpect(status().isForbidden());
    }

    @Test
    void superAdministratorCanSwitchSchool() throws Exception {
        UUID school = UUID.randomUUID();
        mvc.perform(get("/api/v1/test-probe/tenant")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.superAdminBearer(tokens))
                        .header(TenantResolutionFilter.SCHOOL_HEADER, school.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.schoolId").value(school.toString()));
    }

    @Test
    void authorizationIsByPermissionCode() throws Exception {
        UUID school = UUID.randomUUID();
        mvc.perform(get("/api/v1/test-probe/finance")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.bearer(tokens, school, "STUDENT_VIEW")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/test-probe/finance")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.bearer(tokens, school, "FINANCE_PAYMENT_VIEW")))
                .andExpect(status().isOk());
    }
}
