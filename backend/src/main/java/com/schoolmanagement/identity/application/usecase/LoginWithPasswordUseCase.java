package com.schoolmanagement.identity.application.usecase;

import com.schoolmanagement.audit.AuditAction;
import com.schoolmanagement.audit.AuditActivity;
import com.schoolmanagement.audit.AuditApi;
import com.schoolmanagement.identity.application.IdentityProperties;
import com.schoolmanagement.identity.application.SessionIssuer;
import com.schoolmanagement.identity.application.dto.request.LoginRequest;
import com.schoolmanagement.identity.application.dto.response.LoginResponse;
import com.schoolmanagement.identity.application.port.AttemptLimiter;
import com.schoolmanagement.identity.domain.model.User;
import com.schoolmanagement.identity.domain.repository.UserRepository;
import com.schoolmanagement.shared.security.AuthenticationFailedException;
import com.schoolmanagement.shared.web.RateLimitExceededException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Username/email + password sign-in with per-identifier lockout after repeated failures. */
@Service
public class LoginWithPasswordUseCase {


    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final SessionIssuer sessionIssuer;
    private final AttemptLimiter limiter;
    private final AuditApi audit;
    private final IdentityProperties.Login settings;
    private final Clock clock;
    /** Compared against when the user does not exist, so timing does not reveal valid usernames. */
    private final String dummyHash;

    public LoginWithPasswordUseCase(UserRepository users, PasswordEncoder passwordEncoder, SessionIssuer sessionIssuer,
                                    AttemptLimiter limiter, AuditApi audit, IdentityProperties properties, Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.sessionIssuer = sessionIssuer;
        this.limiter = limiter;
        this.audit = audit;
        this.settings = properties.login();
        this.clock = clock;
        this.dummyHash = passwordEncoder.encode("timing-equaliser-not-a-password-1");
    }

    @Transactional
    public LoginResponse login(LoginRequest request) {
        String identifier = request.identifier().trim().toLowerCase(Locale.ROOT);
        String failureKey = "login:failures:" + identifier;
        if (limiter.count(failureKey) >= settings.maxFailures()) {
            throw new RateLimitExceededException("Too many failed sign-in attempts. Try again later.", settings.failureWindow());
        }

        Optional<User> found = users.findByLoginIdentifier(identifier);
        boolean passwordMatches = passwordEncoder.matches(request.password(),
                found.map(User::getPasswordHash).orElse(dummyHash));
        if (found.isEmpty() || !passwordMatches) {
            limiter.increment(failureKey, settings.failureWindow());
            audit.recordIndependently(new AuditActivity(found.map(User::getSchoolId).orElse(null),
                    found.map(User::getId).orElse(null), AuditAction.LOGIN_FAILED, "identity", "User",
                    found.map(User::getId).orElse(null), null, Map.of("identifier", identifier, "method", "PASSWORD")));
            throw new AuthenticationFailedException("Incorrect username or password.");
        }

        User user = found.get();
        LoginResponse response = sessionIssuer.issue(user);
        limiter.reset(failureKey);
        user.recordLogin(OffsetDateTime.now(clock));
        audit.record(new AuditActivity(user.getSchoolId(), user.getId(), AuditAction.LOGIN, "identity", "User",
                user.getId(), null, Map.of("method", "PASSWORD")));
        return response;
    }
}
