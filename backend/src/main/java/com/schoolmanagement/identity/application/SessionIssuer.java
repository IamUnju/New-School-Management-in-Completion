package com.schoolmanagement.identity.application;

import com.schoolmanagement.identity.IdentitySchoolDirectory;
import com.schoolmanagement.identity.application.dto.response.LoginResponse;
import com.schoolmanagement.identity.application.dto.response.SessionUserResponse;
import com.schoolmanagement.identity.domain.exception.AccountUnavailableException;
import com.schoolmanagement.identity.domain.model.User;
import com.schoolmanagement.identity.domain.model.UserSession;
import com.schoolmanagement.identity.domain.repository.UserSessionRepository;
import com.schoolmanagement.identity.domain.service.PermissionResolver;
import com.schoolmanagement.shared.security.AuthenticatedUser;
import com.schoolmanagement.shared.security.jwt.JwtTokenService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;

/** Opens a refresh-token session and issues the token pair for a verified user. */
@Service
public class SessionIssuer {

    private final UserSessionRepository sessions;
    private final JwtTokenService tokens;
    private final PermissionResolver permissionResolver;
    private final ObjectProvider<IdentitySchoolDirectory> schoolDirectory;
    private final Clock clock;

    public SessionIssuer(UserSessionRepository sessions, JwtTokenService tokens, PermissionResolver permissionResolver,
                         ObjectProvider<IdentitySchoolDirectory> schoolDirectory, Clock clock) {
        this.sessions = sessions;
        this.tokens = tokens;
        this.permissionResolver = permissionResolver;
        this.schoolDirectory = schoolDirectory;
        this.clock = clock;
    }

    /** Verifies the account can sign in now: active user, active school. Returns the school, if any. */
    public Optional<IdentitySchoolDirectory.SchoolEntry> checkCanSignIn(User user) {
        if (!user.isActive()) {
            throw new AccountUnavailableException("This account is deactivated. Contact your school administrator.");
        }
        if (user.getSchoolId() == null) {
            return Optional.empty();
        }
        Optional<IdentitySchoolDirectory.SchoolEntry> school = Optional.ofNullable(schoolDirectory.getIfAvailable())
                .flatMap(directory -> directory.findSchool(user.getSchoolId()));
        if (school.isPresent() && !school.get().active()) {
            throw new AccountUnavailableException("This school's account is suspended. Contact the platform administrator.");
        }
        return school;
    }

    public LoginResponse issue(User user) {
        Optional<IdentitySchoolDirectory.SchoolEntry> school = checkCanSignIn(user);
        OffsetDateTime now = OffsetDateTime.now(clock);
        String refreshToken = tokens.generateRefreshToken();
        UserSession session = sessions.save(UserSession.open(user.getId(), tokens.hashRefreshToken(refreshToken),
                OffsetDateTime.ofInstant(tokens.refreshTokenExpiry(), clock.getZone()), now));
        AuthenticatedUser principal = permissionResolver.resolve(user);
        JwtTokenService.IssuedAccessToken access = tokens.issueAccessToken(principal, session.getId());
        return new LoginResponse(access.token(), access.expiresAt(), refreshToken, toSessionUser(user, principal,
                school.map(IdentitySchoolDirectory.SchoolEntry::schoolName).orElse(null)));
    }

    public SessionUserResponse describe(User user) {
        AuthenticatedUser principal = permissionResolver.resolve(user);
        String schoolName = user.getSchoolId() == null ? null
                : Optional.ofNullable(schoolDirectory.getIfAvailable())
                .flatMap(directory -> directory.findSchool(user.getSchoolId()))
                .map(IdentitySchoolDirectory.SchoolEntry::schoolName).orElse(null);
        return toSessionUser(user, principal, schoolName);
    }

    private static SessionUserResponse toSessionUser(User user, AuthenticatedUser principal, String schoolName) {
        return new SessionUserResponse(user.getId(), user.getUsername(), user.displayName(), user.getSchoolId(),
                schoolName, principal.roles().stream().sorted().toList(), principal.permissions().stream().sorted().toList(),
                principal.superAdministrator());
    }
}
