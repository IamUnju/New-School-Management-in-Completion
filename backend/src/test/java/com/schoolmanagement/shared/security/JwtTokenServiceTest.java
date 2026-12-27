package com.schoolmanagement.shared.security;

import com.schoolmanagement.shared.security.jwt.JwtAuthenticationConverter;
import com.schoolmanagement.shared.security.jwt.JwtConfig;
import com.schoolmanagement.shared.security.jwt.JwtProperties;
import com.schoolmanagement.shared.security.jwt.JwtTokenService;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

import javax.crypto.SecretKey;
import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenServiceTest {

    private final JwtProperties properties = new JwtProperties("school-management",
            "unit-test-secret-0123456789abcdef0123456789", Duration.ofMinutes(15), Duration.ofDays(30));

    @Test
    void issuedTokenRoundTripsIntoAuthenticatedUser() throws Exception {
        JwtConfig config = new JwtConfig();
        SecretKey key = invoke(config, "jwtSigningKey", properties);
        JwtTokenService service = new JwtTokenService(invoke(config, "jwtEncoder", key), properties, Clock.systemUTC());
        JwtDecoder decoder = invoke(config, "jwtDecoder", key, properties);

        UUID userId = UUID.randomUUID();
        UUID schoolId = UUID.randomUUID();
        AuthenticatedUser user = new AuthenticatedUser(userId, "accountant", schoolId, Set.of("Accountant"),
                Set.of("FINANCE_PAYMENT_VIEW", "FINANCE_PAYMENT_CREATE"), false);

        JwtTokenService.IssuedAccessToken token = service.issueAccessToken(user, UUID.randomUUID());
        UserAuthenticationToken authentication =
                (UserAuthenticationToken) new JwtAuthenticationConverter().convert(decoder.decode(token.token()));

        assertThat(authentication.getPrincipal()).isEqualTo(user);
        assertThat(authentication.getAuthorities()).extracting(Object::toString)
                .containsExactlyInAnyOrder("FINANCE_PAYMENT_VIEW", "FINANCE_PAYMENT_CREATE");
    }

    @Test
    void rejectsExpiredAndForeignTokens() throws Exception {
        JwtConfig config = new JwtConfig();
        SecretKey key = invoke(config, "jwtSigningKey", properties);
        Clock past = Clock.fixed(Instant.now().minus(Duration.ofHours(1)), ZoneOffset.UTC);
        JwtTokenService expiredIssuer = new JwtTokenService(invoke(config, "jwtEncoder", key), properties, past);
        JwtDecoder decoder = invoke(config, "jwtDecoder", key, properties);
        AuthenticatedUser user = new AuthenticatedUser(UUID.randomUUID(), "teacher", UUID.randomUUID(), Set.of(), Set.of(), false);

        String expired = expiredIssuer.issueAccessToken(user, null).token();
        assertThatThrownBy(() -> decoder.decode(expired)).isInstanceOf(JwtException.class);

        JwtProperties otherProps = new JwtProperties("school-management", "another-secret-0123456789abcdef0123456789",
                Duration.ofMinutes(15), Duration.ofDays(30));
        SecretKey otherKey = invoke(config, "jwtSigningKey", otherProps);
        String foreign = new JwtTokenService(invoke(config, "jwtEncoder", otherKey), otherProps, Clock.systemUTC())
                .issueAccessToken(user, null).token();
        assertThatThrownBy(() -> decoder.decode(foreign)).isInstanceOf(JwtException.class);
    }

    @Test
    void refreshTokensAreRandomAndHashedDeterministically() {
        JwtTokenService service = new JwtTokenService(null, properties, Clock.systemUTC());
        String a = service.generateRefreshToken();
        String b = service.generateRefreshToken();
        assertThat(a).isNotEqualTo(b).hasSizeGreaterThanOrEqualTo(43);
        assertThat(service.hashRefreshToken(a)).isEqualTo(service.hashRefreshToken(a)).hasSize(64).isNotEqualTo(a);
    }

    @SuppressWarnings("unchecked")
    private static <T> T invoke(Object target, String name, Object... args) throws Exception {
        for (Method method : target.getClass().getDeclaredMethods()) {
            if (method.getName().equals(name) && method.getParameterCount() == args.length) {
                method.setAccessible(true);
                return (T) method.invoke(target, args);
            }
        }
        throw new NoSuchMethodException(name);
    }
}
