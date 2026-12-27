package com.schoolmanagement.identity.application.usecase;

import com.schoolmanagement.audit.AuditAction;
import com.schoolmanagement.audit.AuditActivity;
import com.schoolmanagement.audit.AuditApi;
import com.schoolmanagement.identity.application.SessionIssuer;
import com.schoolmanagement.identity.application.dto.response.LoginResponse;
import com.schoolmanagement.identity.domain.model.User;
import com.schoolmanagement.identity.domain.model.UserSession;
import com.schoolmanagement.identity.domain.repository.UserRepository;
import com.schoolmanagement.identity.domain.repository.UserSessionRepository;
import com.schoolmanagement.shared.security.AuthenticationFailedException;
import com.schoolmanagement.shared.security.jwt.JwtTokenService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Map;

/**
 * Exchanges a refresh token for a new token pair. Refresh tokens rotate: the presented session is
 * revoked and a new one opened. Presenting an already-revoked token means it was stolen or replayed,
 * so every session of that user is revoked.
 */
@Service
public class RefreshSessionUseCase {

    private static final Logger log = LoggerFactory.getLogger(RefreshSessionUseCase.class);

    private final UserSessionRepository sessions;
    private final UserRepository users;
    private final JwtTokenService tokens;
    private final SessionIssuer sessionIssuer;
    private final AuditApi audit;
    private final TransactionTemplate independentTransaction;
    private final Clock clock;

    public RefreshSessionUseCase(UserSessionRepository sessions, UserRepository users, JwtTokenService tokens,
                                 SessionIssuer sessionIssuer, AuditApi audit, PlatformTransactionManager transactionManager,
                                 Clock clock) {
        this.sessions = sessions;
        this.users = users;
        this.tokens = tokens;
        this.sessionIssuer = sessionIssuer;
        this.audit = audit;
        this.independentTransaction = new TransactionTemplate(transactionManager);
        this.independentTransaction.setPropagationBehavior(Propagation.REQUIRES_NEW.value());
        this.clock = clock;
    }

    @Transactional
    public LoginResponse refresh(String refreshToken) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        UserSession session = sessions.findByRefreshTokenHashForUpdate(tokens.hashRefreshToken(refreshToken))
                .orElseThrow(() -> new AuthenticationFailedException("Session expired. Please sign in again."));

        if (session.isRevoked()) {
            revokeAllIndependently(session, now);
            throw new AuthenticationFailedException("Session expired. Please sign in again.");
        }
        if (!session.isUsable(now)) {
            throw new AuthenticationFailedException("Session expired. Please sign in again.");
        }

        User user = users.findWithAuthorities(session.getUserId())
                .orElseThrow(() -> new AuthenticationFailedException("Session expired. Please sign in again."));
        session.revoke(now);
        return sessionIssuer.issue(user);
    }

    /** Runs in its own transaction so the revocation survives the 401 thrown afterwards. */
    private void revokeAllIndependently(UserSession session, OffsetDateTime now) {
        log.warn("Refresh token reuse detected for user {}; revoking all sessions", session.getUserId());
        independentTransaction.executeWithoutResult(status -> {
            sessions.revokeAllForUser(session.getUserId(), now);
            audit.record(new AuditActivity(null, session.getUserId(), AuditAction.LOGOUT, "identity", "UserSession",
                    session.getId(), null, Map.of("reason", "REFRESH_TOKEN_REUSE")));
        });
    }
}
