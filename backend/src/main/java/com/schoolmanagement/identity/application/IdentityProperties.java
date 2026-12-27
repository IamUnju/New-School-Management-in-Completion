package com.schoolmanagement.identity.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "app.identity")
public record IdentityProperties(Otp otp, Login login, Bootstrap bootstrap) {

    public IdentityProperties {
        otp = otp == null ? new Otp(null, 0, 0, 0, null, null, false) : otp;
        login = login == null ? new Login(0, null) : login;
        bootstrap = bootstrap == null ? new Bootstrap(null, null, null) : bootstrap;
    }

    /**
     * @param ttl            code lifetime (5 minutes)
     * @param length         digits
     * @param maxAttempts    wrong guesses before the code is burned
     * @param maxRequests    codes per phone per request window
     * @param requestWindow  window for maxRequests
     * @param cooldown       minimum time between two codes to the same phone
     * @param logCodes       development only: write codes to the log
     */
    public record Otp(Duration ttl, int length, int maxAttempts, int maxRequests, Duration requestWindow,
                      Duration cooldown, boolean logCodes) {
        public Otp {
            ttl = ttl == null ? Duration.ofMinutes(5) : ttl;
            length = length <= 0 ? 6 : length;
            maxAttempts = maxAttempts <= 0 ? 5 : maxAttempts;
            maxRequests = maxRequests <= 0 ? 3 : maxRequests;
            requestWindow = requestWindow == null ? Duration.ofMinutes(15) : requestWindow;
            cooldown = cooldown == null ? Duration.ofSeconds(60) : cooldown;
        }
    }

    /** Failed sign-ins per identifier within the window before sign-in is blocked for the window. */
    public record Login(int maxFailures, Duration failureWindow) {
        public Login {
            maxFailures = maxFailures <= 0 ? 10 : maxFailures;
            failureWindow = failureWindow == null ? Duration.ofMinutes(15) : failureWindow;
        }
    }

    /** Creates the first Super Administrator on startup when none exists and a password is configured. */
    public record Bootstrap(String superAdminUsername, String superAdminPassword, String superAdminEmail) {
    }
}
