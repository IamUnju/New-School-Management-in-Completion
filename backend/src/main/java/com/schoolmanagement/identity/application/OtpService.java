package com.schoolmanagement.identity.application;

import com.schoolmanagement.identity.application.port.AttemptLimiter;
import com.schoolmanagement.identity.OtpPurpose;
import com.schoolmanagement.identity.OtpSender;
import com.schoolmanagement.identity.application.port.OtpStore;
import com.schoolmanagement.shared.security.AuthenticationFailedException;
import com.schoolmanagement.shared.security.jwt.JwtProperties;
import com.schoolmanagement.shared.web.RateLimitExceededException;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;

/**
 * Issues and verifies one-time codes. Codes are stored hashed (SHA-256 with a server-side pepper),
 * expire after 5 minutes, allow a limited number of guesses, and are rate limited per subject.
 */
@Service
public class OtpService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final OtpStore store;
    private final OtpSender sender;
    private final AttemptLimiter limiter;
    private final IdentityProperties.Otp settings;
    private final String pepper;

    public OtpService(OtpStore store, OtpSender sender, AttemptLimiter limiter, IdentityProperties properties,
                      JwtProperties jwtProperties) {
        this.store = store;
        this.sender = sender;
        this.limiter = limiter;
        this.settings = properties.otp();
        this.pepper = jwtProperties.secret();
    }

    /**
     * Enforces the request limits for the subject. Called before looking up whether the subject exists,
     * so that probing unknown numbers is limited too.
     */
    public void checkRequestAllowed(OtpPurpose purpose, String subject) {
        String base = "otp:" + purpose + ":" + subject;
        if (!limiter.acquireCooldown(base + ":cooldown", settings.cooldown())) {
            throw new RateLimitExceededException("Please wait before requesting another code.", settings.cooldown());
        }
        if (limiter.increment(base + ":requests", settings.requestWindow()) > settings.maxRequests()) {
            throw new RateLimitExceededException("Too many codes requested. Try again later.", settings.requestWindow());
        }
    }

    /** Generates, stores and sends a new code for the subject; any previous code is replaced. */
    public void issue(OtpPurpose purpose, String subject, String phoneE164) {
        String code = generateCode();
        store.save(key(purpose, subject), hash(subject, code), settings.ttl());
        sender.send(phoneE164, code, purpose);
    }

    /** Verifies and consumes the code. Throws 401 when wrong, expired or out of attempts. */
    public void verify(OtpPurpose purpose, String subject, String code) {
        String key = key(purpose, subject);
        OtpStore.StoredOtp stored = store.find(key)
                .orElseThrow(() -> new AuthenticationFailedException("The code is invalid or has expired."));
        if (stored.attempts() >= settings.maxAttempts()) {
            store.delete(key);
            throw new AuthenticationFailedException("The code is invalid or has expired.");
        }
        boolean matches = code != null && MessageDigest.isEqual(
                stored.codeHash().getBytes(StandardCharsets.UTF_8), hash(subject, code.trim()).getBytes(StandardCharsets.UTF_8));
        if (!matches) {
            if (store.incrementAttempts(key) >= settings.maxAttempts()) {
                store.delete(key);
            }
            throw new AuthenticationFailedException("The code is invalid or has expired.");
        }
        store.delete(key);
    }

    public long ttlSeconds() {
        return settings.ttl().toSeconds();
    }

    private String generateCode() {
        int bound = (int) Math.pow(10, settings.length());
        return String.format("%0" + settings.length() + "d", RANDOM.nextInt(bound));
    }

    private static String key(OtpPurpose purpose, String subject) {
        return "otp:" + purpose + ":" + subject + ":code";
    }

    private String hash(String subject, String code) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest((pepper + "|" + subject + "|" + code).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
