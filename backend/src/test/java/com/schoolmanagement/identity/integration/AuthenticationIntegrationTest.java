package com.schoolmanagement.identity.integration;

import com.schoolmanagement.support.CapturingOtpSender;
import com.schoolmanagement.support.IntegrationTest;
import com.schoolmanagement.support.TestApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class AuthenticationIntegrationTest {

    @Autowired
    TestApi api;

    @Autowired
    CapturingOtpSender otp;

    TestApi.OnboardedSchool school;

    @BeforeEach
    void setUp() {
        school = api.onboardSchool("Mwanza");
    }

    @Test
    void passwordLoginReturnsTokensAndProfile() {
        JsonNode login = api.login(school.adminUsername(), TestApi.ADMIN_PASSWORD);
        assertThat(login.path("accessToken").asString()).isNotBlank();
        assertThat(login.path("refreshToken").asString()).isNotBlank();
        assertThat(login.path("user").path("displayName").asString()).isEqualTo("Asha Mwakyusa");
        assertThat(login.path("user").path("roles").get(0).asString()).isEqualTo("School Administrator");

        // case-insensitive identifier
        api.login(school.adminUsername().toUpperCase(), TestApi.ADMIN_PASSWORD);
    }

    @Test
    void wrongPasswordIsRejectedAndRepeatedFailuresLockTheIdentifier() {
        String username = "locked." + System.nanoTime();
        api.createUser(school.adminToken(), username, "Correct2026x", null, "Teacher");
        for (int i = 0; i < 10; i++) {
            api.post("/api/v1/auth/login", Map.of("identifier", username, "password", "wrong-" + i), null).expect(401);
        }
        api.post("/api/v1/auth/login", Map.of("identifier", username, "password", "Correct2026x"), null).expect(429);
        api.post("/api/v1/auth/login", Map.of("identifier", "nobody." + System.nanoTime(), "password", "x"), null).expect(401);
    }

    @Test
    void refreshTokensRotateAndReuseRevokesEverything() {
        JsonNode login = api.login(school.adminUsername(), TestApi.ADMIN_PASSWORD);
        String first = login.path("refreshToken").asString();

        JsonNode refreshed = api.post("/api/v1/auth/refresh", Map.of("refreshToken", first), null).expect(200).data();
        String second = refreshed.path("refreshToken").asString();
        assertThat(second).isNotEqualTo(first);
        assertThat(refreshed.path("user").path("permissions")).isNotEmpty();

        // replaying the old token: rejected, and the new one is revoked too (theft detection)
        api.post("/api/v1/auth/refresh", Map.of("refreshToken", first), null).expect(401);
        api.post("/api/v1/auth/refresh", Map.of("refreshToken", second), null).expect(401);
    }

    @Test
    void logoutRevokesTheSession() {
        String refresh = api.login(school.adminUsername(), TestApi.ADMIN_PASSWORD).path("refreshToken").asString();
        api.post("/api/v1/auth/logout", Map.of("refreshToken", refresh), null).expect(200);
        api.post("/api/v1/auth/refresh", Map.of("refreshToken", refresh), null).expect(401);
        api.post("/api/v1/auth/logout", Map.of("refreshToken", "unknown-token"), null).expect(200);
    }

    @Test
    void parentSignsInWithPhoneAndSmsCode() {
        String[] phone = TestApi.randomPhone();
        String username = "parent." + System.nanoTime();
        api.createUser(school.adminToken(), username, "Mzazi2026pw", phone[0], "Parent");

        JsonNode requested = api.post("/api/v1/auth/otp/request", Map.of("phone", phone[0]), null).expect(200).data();
        assertThat(requested.path("expiresInSeconds").asLong()).isEqualTo(300);
        String code = otp.lastCode(phone[1]).orElseThrow();

        String wrong = code.equals("000000") ? "111111" : "000000";
        api.post("/api/v1/auth/otp/verify", Map.of("phone", phone[0], "code", wrong), null).expect(401);

        JsonNode login = api.post("/api/v1/auth/otp/verify", Map.of("phone", "+255 " + phone[0].substring(1), "code", code), null)
                .expect(200).data();
        List<String> permissions = new ArrayList<>();
        login.path("user").path("permissions").forEach(p -> permissions.add(p.asString()));
        assertThat(permissions).contains("PORTAL_PARENT_ACCESS");

        // a code works once
        api.post("/api/v1/auth/otp/verify", Map.of("phone", phone[0], "code", code), null).expect(401);
    }

    @Test
    void otpIsOnlySentToParentAccountsButTheAnswerLooksTheSame() {
        String[] phone = TestApi.randomPhone();
        api.createUser(school.adminToken(), "staff." + System.nanoTime(), "Mtumishi2026", phone[0], "Teacher");
        api.post("/api/v1/auth/otp/request", Map.of("phone", phone[0]), null).expect(200);
        assertThat(otp.lastCode(phone[1])).isEmpty();

        String[] unknown = TestApi.randomPhone();
        api.post("/api/v1/auth/otp/request", Map.of("phone", unknown[0]), null).expect(200);
        assertThat(otp.lastCode(unknown[1])).isEmpty();
        api.post("/api/v1/auth/otp/request", Map.of("phone", "12345"), null).expect(422);
    }

    @Test
    void otpRequestsAreRateLimitedPerPhone() {
        String[] phone = TestApi.randomPhone();
        for (int i = 0; i < 3; i++) {
            api.post("/api/v1/auth/otp/request", Map.of("phone", phone[0]), null).expect(200);
        }
        api.post("/api/v1/auth/otp/request", Map.of("phone", phone[0]), null).expect(429);
    }

    @Test
    void passwordResetBySmsCodeRevokesSessions() {
        String[] phone = TestApi.randomPhone();
        String username = "reset." + System.nanoTime();
        api.createUser(school.adminToken(), username, "OldPass2026", phone[0], "Accountant");
        String refresh = api.login(username, "OldPass2026").path("refreshToken").asString();

        api.post("/api/v1/auth/password-reset/request", Map.of("identifier", username), null).expect(200);
        String code = otp.lastCode(phone[1]).orElseThrow();

        api.post("/api/v1/auth/password-reset/confirm",
                Map.of("identifier", username, "code", code, "newPassword", "weak"), null).expect(400);
        api.post("/api/v1/auth/password-reset/confirm",
                Map.of("identifier", username, "code", code, "newPassword", "NewPass2026"), null).expect(200);

        api.post("/api/v1/auth/refresh", Map.of("refreshToken", refresh), null).expect(401);
        api.post("/api/v1/auth/login", Map.of("identifier", username, "password", "OldPass2026"), null).expect(401);
        api.login(username, "NewPass2026");
    }

    @Test
    void usersChangeTheirOwnPassword() {
        String username = "self." + System.nanoTime();
        api.createUser(school.adminToken(), username, "First2026pw", null, "Teacher");
        String token = api.token(username, "First2026pw");
        api.post("/api/v1/account/password", Map.of("currentPassword", "nope", "newPassword", "Second2026pw"), token).expect(422);
        api.post("/api/v1/account/password", Map.of("currentPassword", "First2026pw", "newPassword", "Second2026pw"), token).expect(200);
        api.login(username, "Second2026pw");
    }
}
