package com.schoolmanagement.identity.application.usecase;

import com.schoolmanagement.audit.AuditAction;
import com.schoolmanagement.audit.AuditActivity;
import com.schoolmanagement.audit.AuditApi;
import com.schoolmanagement.identity.application.SessionIssuer;
import com.schoolmanagement.identity.application.dto.response.SessionUserResponse;
import com.schoolmanagement.identity.domain.model.User;
import com.schoolmanagement.identity.domain.repository.UserRepository;
import com.schoolmanagement.identity.domain.service.PasswordPolicy;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.CurrentUser;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The signed-in user's own account: profile with current permissions, and password change. */
@Service
public class AccountUseCase {

    private final UserRepository users;
    private final SessionIssuer sessionIssuer;
    private final PasswordEncoder passwordEncoder;
    private final AuditApi audit;

    public AccountUseCase(UserRepository users, SessionIssuer sessionIssuer, PasswordEncoder passwordEncoder, AuditApi audit) {
        this.users = users;
        this.sessionIssuer = sessionIssuer;
        this.passwordEncoder = passwordEncoder;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public SessionUserResponse me() {
        return sessionIssuer.describe(currentUser());
    }

    @Transactional
    public void changePassword(String currentPassword, String newPassword) {
        User user = currentUser();
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new BusinessRuleViolationException("PASSWORD_INCORRECT", "The current password is incorrect.");
        }
        PasswordPolicy.validate(newPassword, user.getUsername());
        user.changePasswordHash(passwordEncoder.encode(newPassword));
        audit.record(AuditActivity.of(user.getSchoolId(), user.getId(), AuditAction.PASSWORD_CHANGE, "identity", "User",
                user.getId()));
    }

    private User currentUser() {
        return users.findWithAuthorities(CurrentUser.userId())
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
    }
}
