package com.schoolmanagement.shared.web.ratelimit;

import com.schoolmanagement.shared.security.CurrentUser;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;

/**
 * Fixed-window request limiter for {@code /api/**}: one Redis counter per caller per minute. It runs twice:
 * {@link Stage#CLIENT} before the token is checked (every request per client IP, so floods of invalid tokens are
 * counted too; payment webhooks have their own allowance), and {@link Stage#ACCOUNT} after authentication (per
 * signed-in user, or per IP for anonymous calls). The client IP is (resolved from X-Forwarded-For by the framework's
 * forwarded-header handling; nginx overwrites that header, so clients cannot choose it). Health probes and CORS
 * pre-flights are not counted. When Redis cannot be reached the request is let through: the API stays available, and
 * nginx still limits sign-in attempts.
 */
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);
    private static final Duration WINDOW = Duration.ofMinutes(1);
    static final String KEY_PREFIX = "sms:rl:";

    public enum Stage {
        CLIENT,
        ACCOUNT
    }

    private final StringRedisTemplate redis;
    private final RateLimitProperties properties;
    private final Clock clock;
    private final Stage stage;

    public RateLimitFilter(Stage stage, StringRedisTemplate redis, RateLimitProperties properties, Clock clock) {
        this.stage = stage;
        this.redis = redis;
        this.properties = properties;
        this.clock = clock;
    }

    /** Both stages are instances of this class: each needs its own "already filtered" marker, or the second never runs. */
    @Override
    protected String getAlreadyFilteredAttributeName() {
        return RateLimitFilter.class.getName() + "." + stage + ".FILTERED";
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return !properties.enabled() || "OPTIONS".equals(request.getMethod()) || !path.startsWith("/api/")
                || path.equals("/api/v1/system/ping");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Bucket bucket = bucketOf(request);
        if (bucket == null) {
            chain.doFilter(request, response);
            return;
        }
        long minute = clock.millis() / WINDOW.toMillis();
        String key = KEY_PREFIX + bucket.scope() + ":" + bucket.id() + ":" + minute;
        Long count;
        try {
            count = redis.opsForValue().increment(key);
            if (count != null && count == 1L) {
                redis.expire(key, WINDOW.plusSeconds(10));
            }
        } catch (RuntimeException e) {
            log.warn("Rate limiter unavailable, request allowed: {}", e.getMessage());
            chain.doFilter(request, response);
            return;
        }
        response.setHeader("X-RateLimit-Limit", Integer.toString(bucket.limit()));
        response.setHeader("X-RateLimit-Remaining", Long.toString(Math.max(0, bucket.limit() - (count == null ? 0 : count))));
        if (count != null && count > bucket.limit()) {
            long retryAfter = Math.max(1, WINDOW.toSeconds() - (clock.millis() / 1000) % WINDOW.toSeconds());
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(retryAfter));
            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            response.getWriter().write("{\"type\":\"https://schoolmanagement.app/problems/rate-limited\",\"title\":"
                    + "\"Too many requests\",\"status\":429,\"detail\":\"Too many requests. Please wait a moment and try again.\"}");
            return;
        }
        chain.doFilter(request, response);
    }

    private record Bucket(String scope, String id, int limit) {
    }

    private Bucket bucketOf(HttpServletRequest request) {
        boolean webhook = request.getRequestURI().startsWith("/api/v1/payments/webhooks/");
        if (stage == Stage.CLIENT) {
            return webhook ? new Bucket("hook", request.getRemoteAddr(), properties.webhookPerMinute())
                    : new Bucket("client", request.getRemoteAddr(), properties.clientPerMinute());
        }
        if (webhook) {
            return null; // already counted in the client stage
        }
        return CurrentUser.findUserId()
                .map(id -> new Bucket("user", id.toString(), properties.userPerMinute()))
                .orElseGet(() -> new Bucket("ip", request.getRemoteAddr(), properties.anonymousPerMinute()));
    }
}
