package com.schoolmanagement.identity.application.dto.response;

import java.time.Instant;

public record LoginResponse(String accessToken, Instant accessTokenExpiresAt, String refreshToken,
                            SessionUserResponse user) {
}
