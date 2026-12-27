package com.schoolmanagement.identity.application.usecase;

import com.schoolmanagement.audit.AuditAction;
import com.schoolmanagement.audit.AuditActivity;
import com.schoolmanagement.audit.AuditApi;
import com.schoolmanagement.identity.domain.repository.UserSessionRepository;
import com.schoolmanagement.shared.security.jwt.JwtTokenService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;

/** Revokes the session of the presented refresh token. Unknown tokens are ignored (idempotent). */
@Service
public class LogoutUseCase {

    private final UserSessionRepository sessions;
    private final JwtTokenService tokens;
    private final AuditApi audit;
    private final Clock clock;

    public LogoutUseCase(UserSessionRepository sessions, JwtTokenService tokens, AuditApi audit, Clock clock) {
        this.sessions = sessions;
        this.tokens = tokens;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional
    public void logout(String refreshToken) {
        sessions.findByRefreshTokenHash(tokens.hashRefreshToken(refreshToken)).ifPresent(session -> {
            if (!session.isRevoked()) {
                session.revoke(OffsetDateTime.now(clock));
                audit.record(AuditActivity.of(null, session.getUserId(), AuditAction.LOGOUT, "identity", "UserSession",
                        session.getId()));
            }
        });
    }
}
