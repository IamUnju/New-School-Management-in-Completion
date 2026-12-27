package com.schoolmanagement.shared.web.ratelimit;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * API-wide request limits per minute (fixed one-minute windows in Redis). Sign-in, OTP and password reset have their
 * own stricter limits in the identity module and at nginx.
 *
 * @param enabled           switch the limiter off (local experiments only)
 * @param userPerMinute     requests per signed-in user
 * @param anonymousPerMinute requests per client IP without a valid token
 * @param webhookPerMinute  payment-provider callbacks per client IP
 * @param clientPerMinute   all requests per client IP, counted before the token is checked (generous: a school office
 *                          or a mobile network shares one public IP between many users)
 */
@Validated
@ConfigurationProperties(prefix = "app.rate-limit")
public record RateLimitProperties(boolean enabled, @Min(1) int userPerMinute, @Min(1) int anonymousPerMinute,
                                  @Min(1) int webhookPerMinute, @Min(1) int clientPerMinute) {
}
