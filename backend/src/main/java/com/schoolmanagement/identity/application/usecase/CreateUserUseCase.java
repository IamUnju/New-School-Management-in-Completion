package com.schoolmanagement.identity.application.usecase;

import com.schoolmanagement.identity.application.UserLookup;
import com.schoolmanagement.identity.application.dto.request.CreateUserRequest;
import com.schoolmanagement.identity.application.dto.response.UserResponse;
import com.schoolmanagement.identity.application.mapper.IdentityMapper;
import com.schoolmanagement.identity.domain.model.Role;
import com.schoolmanagement.identity.domain.model.User;
import com.schoolmanagement.identity.domain.repository.UserRepository;
import com.schoolmanagement.identity.domain.service.PasswordPolicy;
import com.schoolmanagement.identity.domain.service.RoleAssignmentPolicy;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.security.CurrentUser;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;

@Service
public class CreateUserUseCase {

    private final UserRepository users;
    private final UserLookup lookup;
    private final PasswordEncoder passwordEncoder;
    private final IdentityMapper mapper;
    private final Clock clock;

    public CreateUserUseCase(UserRepository users, UserLookup lookup, PasswordEncoder passwordEncoder,
                             IdentityMapper mapper, Clock clock) {
        this.users = users;
        this.lookup = lookup;
        this.passwordEncoder = passwordEncoder;
        this.mapper = mapper;
        this.clock = clock;
    }

    @Transactional
    public UserResponse create(CreateUserRequest request) {
        List<Role> roles = lookup.rolesInCurrentSchool(request.roleIds());
        RoleAssignmentPolicy.checkAssignable(CurrentUser.require(), roles);
        String username = User.normalizeUsername(request.username());
        String email = User.normalizeEmail(request.email());
        if (users.existsByUsername(username)) {
            throw new BusinessRuleViolationException("USERNAME_TAKEN", "This username is already taken.");
        }
        if (email != null && users.existsByEmail(email)) {
            throw new BusinessRuleViolationException("EMAIL_TAKEN", "This email is already used by another account.");
        }
        PasswordPolicy.validate(request.password(), username);
        User user = User.create(TenantContext.requireSchoolId(), username, email, UserLookup.normalizePhone(request.phone()),
                passwordEncoder.encode(request.password()), request.firstName(), request.lastName(), OffsetDateTime.now(clock));
        user.replaceRoles(roles);
        return mapper.toResponse(users.save(user));
    }
}
