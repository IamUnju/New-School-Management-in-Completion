package com.schoolmanagement.identity.application.usecase;

import com.schoolmanagement.audit.AuditAction;
import com.schoolmanagement.audit.AuditActivity;
import com.schoolmanagement.audit.AuditApi;
import com.schoolmanagement.identity.application.UserLookup;
import com.schoolmanagement.identity.application.dto.request.UpdateUserRequest;
import com.schoolmanagement.identity.application.dto.response.UserResponse;
import com.schoolmanagement.identity.application.mapper.IdentityMapper;
import com.schoolmanagement.identity.domain.model.Role;
import com.schoolmanagement.identity.domain.model.User;
import com.schoolmanagement.identity.domain.repository.UserRepository;
import com.schoolmanagement.identity.domain.repository.UserSessionRepository;
import com.schoolmanagement.identity.domain.service.PasswordPolicy;
import com.schoolmanagement.identity.domain.service.RoleAssignmentPolicy;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.security.AuthenticatedUser;
import com.schoolmanagement.shared.security.CurrentUser;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Administrative changes to an existing account in the current school. */
@Service
public class UpdateUserUseCase {

    private final UserRepository users;
    private final UserSessionRepository sessions;
    private final UserLookup lookup;
    private final PasswordEncoder passwordEncoder;
    private final IdentityMapper mapper;
    private final AuditApi audit;
    private final Clock clock;

    public UpdateUserUseCase(UserRepository users, UserSessionRepository sessions, UserLookup lookup,
                             PasswordEncoder passwordEncoder, IdentityMapper mapper, AuditApi audit, Clock clock) {
        this.users = users;
        this.sessions = sessions;
        this.lookup = lookup;
        this.passwordEncoder = passwordEncoder;
        this.mapper = mapper;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional
    public UserResponse updateDetails(UUID userId, UpdateUserRequest request) {
        User user = lookup.userInCurrentSchool(userId);
        String email = User.normalizeEmail(request.email());
        if (email != null && users.existsByEmailAndIdNot(email, userId)) {
            throw new BusinessRuleViolationException("EMAIL_TAKEN", "This email is already used by another account.");
        }
        user.updateContact(email, UserLookup.normalizePhone(request.phone()));
        user.rename(request.firstName(), request.lastName());
        return mapper.toResponse(user);
    }

    /** Role changes are audited explicitly (collections are not part of the automatic entity audit). */
    @Transactional
    public UserResponse assignRoles(UUID userId, Set<UUID> roleIds) {
        AuthenticatedUser actor = CurrentUser.require();
        RoleAssignmentPolicy.checkNotSelf(actor, userId, "change the roles of");
        User user = lookup.userInCurrentSchool(userId);
        List<Role> roles = lookup.rolesInCurrentSchool(roleIds);
        RoleAssignmentPolicy.checkAssignable(actor, roles);
        Set<String> before = user.roleNames();
        user.replaceRoles(roles);
        audit.record(new AuditActivity(user.getSchoolId(), actor.userId(), AuditAction.UPDATE, "identity", "UserRoles",
                user.getId(), Map.of("roles", sorted(before)), Map.of("roles", sorted(user.roleNames()))));
        sessions.revokeAllForUser(userId, OffsetDateTime.now(clock));
        return mapper.toResponse(user);
    }

    @Transactional
    public UserResponse setActive(UUID userId, boolean active) {
        AuthenticatedUser actor = CurrentUser.require();
        RoleAssignmentPolicy.checkNotSelf(actor, userId, active ? "activate" : "deactivate");
        User user = lookup.userInCurrentSchool(userId);
        if (active) {
            user.activate();
        } else {
            user.deactivate();
            sessions.revokeAllForUser(userId, OffsetDateTime.now(clock));
        }
        return mapper.toResponse(user);
    }

    @Transactional
    public void resetPassword(UUID userId, String newPassword) {
        AuthenticatedUser actor = CurrentUser.require();
        User user = lookup.userInCurrentSchool(userId);
        PasswordPolicy.validate(newPassword, user.getUsername());
        user.changePasswordHash(passwordEncoder.encode(newPassword));
        sessions.revokeAllForUser(userId, OffsetDateTime.now(clock));
        audit.record(AuditActivity.of(user.getSchoolId(), actor.userId(), AuditAction.PASSWORD_RESET, "identity", "User",
                user.getId()));
    }

    private static List<String> sorted(Set<String> values) {
        return values.stream().sorted().collect(Collectors.toList());
    }
}
