package com.schoolmanagement.shared.security.jwt;

import com.schoolmanagement.shared.security.AuthenticatedUser;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Issues short-lived access tokens and opaque refresh tokens. Refresh tokens are random 256-bit
 * values; only their SHA-256 hash is stored (identity.user_sessions.refresh_token_hash).
 */
@Service
public class JwtTokenService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final JwtEncoder encoder;
    private final JwtProperties properties;
    private final Clock clock;

    public JwtTokenService(JwtEncoder encoder, JwtProperties properties, Clock clock) {
        this.encoder = encoder;
        this.properties = properties;
        this.clock = clock;
    }

    public IssuedAccessToken issueAccessToken(AuthenticatedUser user, UUID sessionId) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(properties.accessTokenTtl());
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(properties.issuer())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .subject(user.username())
                .id(UUID.randomUUID().toString())
                .claim(JwtClaims.USER_ID, user.userId().toString())
                .claim(JwtClaims.ROLES, user.roles())
                .claim(JwtClaims.PERMISSIONS, user.permissions())
                .claim(JwtClaims.SUPER_ADMINISTRATOR, user.superAdministrator());
        if (user.schoolId() != null) {
            claims.claim(JwtClaims.SCHOOL_ID, user.schoolId().toString());
        }
        if (sessionId != null) {
            claims.claim(JwtClaims.SESSION_ID, sessionId.toString());
        }
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
        return new IssuedAccessToken(token, expiresAt);
    }

    /** Generates a new random refresh token (returned to the client once, never stored in clear). */
    public String generateRefreshToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public String hashRefreshToken(String refreshToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(refreshToken.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    public Instant refreshTokenExpiry() {
        return clock.instant().plus(properties.refreshTokenTtl());
    }

    public record IssuedAccessToken(String token, Instant expiresAt) {
    }
}
