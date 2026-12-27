package com.schoolmanagement.support;

import com.schoolmanagement.shared.security.AuthenticatedUser;
import com.schoolmanagement.shared.security.jwt.JwtTokenService;

import java.util.Set;
import java.util.UUID;

/** Mints real signed access tokens for MockMvc tests. */
public final class TestTokens {

    private TestTokens() {
    }

    public static String bearer(JwtTokenService tokens, UUID schoolId, String... permissions) {
        AuthenticatedUser user = new AuthenticatedUser(UUID.randomUUID(), "user-" + UUID.randomUUID(), schoolId,
                Set.of("Test Role"), Set.of(permissions), false);
        return "Bearer " + tokens.issueAccessToken(user, null).token();
    }

    public static String superAdminBearer(JwtTokenService tokens) {
        AuthenticatedUser user = new AuthenticatedUser(UUID.randomUUID(), "superadmin", null,
                Set.of("Super Administrator"), Set.of(), true);
        return "Bearer " + tokens.issueAccessToken(user, null).token();
    }
}
