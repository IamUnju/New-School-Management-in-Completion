package com.schoolmanagement.identity.application;

import com.schoolmanagement.identity.DefaultRole;
import com.schoolmanagement.identity.IdentityApi;
import com.schoolmanagement.identity.NewUserAccount;
import com.schoolmanagement.identity.UserAccountSummary;
import com.schoolmanagement.identity.application.usecase.ProvisionSchoolRolesUseCase;
import com.schoolmanagement.identity.domain.model.Role;
import com.schoolmanagement.identity.domain.model.User;
import com.schoolmanagement.identity.domain.repository.RoleRepository;
import com.schoolmanagement.identity.domain.repository.UserRepository;
import com.schoolmanagement.identity.domain.service.PasswordPolicy;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
class IdentityApiImpl implements IdentityApi {

    private final ProvisionSchoolRolesUseCase provisionRoles;
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    IdentityApiImpl(ProvisionSchoolRolesUseCase provisionRoles, UserRepository users, RoleRepository roles,
                    PasswordEncoder passwordEncoder, Clock clock) {
        this.provisionRoles = provisionRoles;
        this.users = users;
        this.roles = roles;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void provisionDefaultRoles(UUID schoolId) {
        provisionRoles.provision(schoolId);
    }

    @Override
    @Transactional
    public UUID createUserAccount(NewUserAccount account) {
        Objects.requireNonNull(account.schoolId(), "schoolId");
        String username = User.normalizeUsername(account.username());
        String email = User.normalizeEmail(account.email());
        if (users.existsByUsername(username)) {
            throw new BusinessRuleViolationException("USERNAME_TAKEN", "Username '" + username + "' is already taken.");
        }
        if (email != null && users.existsByEmail(email)) {
            throw new BusinessRuleViolationException("EMAIL_TAKEN", "This email is already used by another account.");
        }
        PasswordPolicy.validate(account.password(), username);
        List<String> roleNames = account.roles().stream().map(DefaultRole::roleName).toList();
        List<Role> assigned = roles.findBySchoolIdAndNameIn(account.schoolId(), roleNames);
        if (assigned.size() != roleNames.size()) {
            throw new IllegalStateException("Default roles are not provisioned for school " + account.schoolId());
        }
        User user = User.create(account.schoolId(), username, email, UserLookup.normalizePhone(account.phone()),
                passwordEncoder.encode(account.password()), account.firstName(), account.lastName(), OffsetDateTime.now(clock));
        user.replaceRoles(assigned);
        return users.save(user).getId();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserAccountSummary> findUser(UUID userId) {
        return users.findById(userId).map(user -> new UserAccountSummary(user.getId(), user.getSchoolId(),
                user.getUsername(), user.displayName(), user.getPhone(), user.isActive()));
    }
}
