package com.schoolmanagement.identity.application.usecase;

import com.schoolmanagement.audit.AuditAction;
import com.schoolmanagement.audit.AuditActivity;
import com.schoolmanagement.audit.AuditApi;
import com.schoolmanagement.identity.application.OtpService;
import com.schoolmanagement.identity.application.dto.response.OtpRequestResponse;
import com.schoolmanagement.identity.OtpPurpose;
import com.schoolmanagement.identity.domain.model.User;
import com.schoolmanagement.identity.domain.repository.UserRepository;
import com.schoolmanagement.identity.domain.repository.UserSessionRepository;
import com.schoolmanagement.identity.domain.service.PasswordPolicy;
import com.schoolmanagement.shared.domain.PhoneNumbers;
import com.schoolmanagement.shared.security.AuthenticationFailedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Self-service password reset: a code is sent by SMS to the phone on the account, then the code and a
 * new password are submitted. All sessions are revoked after a reset. Responses never reveal whether
 * the account exists.
 */
@Service
public class PasswordResetUseCase {

    private final UserRepository users;
    private final UserSessionRepository sessions;
    private final OtpService otp;
    private final PasswordEncoder passwordEncoder;
    private final AuditApi audit;
    private final Clock clock;

    public PasswordResetUseCase(UserRepository users, UserSessionRepository sessions, OtpService otp,
                                PasswordEncoder passwordEncoder, AuditApi audit, Clock clock) {
        this.users = users;
        this.sessions = sessions;
        this.otp = otp;
        this.passwordEncoder = passwordEncoder;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public OtpRequestResponse request(String identifier) {
        String subject = identifier.trim().toLowerCase(Locale.ROOT);
        otp.checkRequestAllowed(OtpPurpose.PASSWORD_RESET, subject);
        findAccount(subject)
                .filter(User::isActive)
                .filter(user -> user.getPhone() != null)
                .ifPresent(user -> otp.issue(OtpPurpose.PASSWORD_RESET, user.getId().toString(), user.getPhone()));
        return new OtpRequestResponse(otp.ttlSeconds());
    }

    @Transactional
    public void confirm(String identifier, String code, String newPassword) {
        User user = findAccount(identifier.trim().toLowerCase(Locale.ROOT)).filter(User::isActive)
                .orElseThrow(() -> new AuthenticationFailedException("The code is invalid or has expired."));
        otp.verify(OtpPurpose.PASSWORD_RESET, user.getId().toString(), code);
        PasswordPolicy.validate(newPassword, user.getUsername());
        user.changePasswordHash(passwordEncoder.encode(newPassword));
        sessions.revokeAllForUser(user.getId(), OffsetDateTime.now(clock));
        audit.record(AuditActivity.of(user.getSchoolId(), user.getId(), AuditAction.PASSWORD_RESET, "identity", "User",
                user.getId()));
    }

    /** By username/email, or by phone when exactly one active account has it. */
    private Optional<User> findAccount(String identifier) {
        Optional<User> byLogin = users.findByLoginIdentifier(identifier);
        if (byLogin.isPresent() || !PhoneNumbers.isValid(identifier)) {
            return byLogin;
        }
        List<User> byPhone = users.findByPhoneAndActiveTrue(PhoneNumbers.normalize(identifier));
        return byPhone.size() == 1 ? Optional.of(byPhone.getFirst()) : Optional.empty();
    }
}
