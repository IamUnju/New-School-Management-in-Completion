package com.schoolmanagement.identity.application;

import com.schoolmanagement.identity.domain.model.Role;
import com.schoolmanagement.identity.domain.model.User;
import com.schoolmanagement.identity.domain.repository.RoleRepository;
import com.schoolmanagement.identity.domain.repository.UserRepository;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.PhoneNumbers;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** School-scoped loading of users and roles: anything outside the current school is "not found". */
@Component
public class UserLookup {

    private final UserRepository users;
    private final RoleRepository roles;

    public UserLookup(UserRepository users, RoleRepository roles) {
        this.users = users;
        this.roles = roles;
    }

    public User userInCurrentSchool(UUID userId) {
        return users.findByIdAndSchoolId(userId, TenantContext.requireSchoolId())
                .orElseThrow(() -> new ResourceNotFoundException("User", userId));
    }

    public Role roleInCurrentSchool(UUID roleId) {
        return roles.findByIdAndSchoolId(roleId, TenantContext.requireSchoolId())
                .orElseThrow(() -> new ResourceNotFoundException("Role", roleId));
    }

    public List<Role> rolesInCurrentSchool(Set<UUID> roleIds) {
        List<Role> found = roles.findBySchoolIdAndIdIn(TenantContext.requireSchoolId(), roleIds);
        if (found.size() != new HashSet<>(roleIds).size()) {
            throw new ResourceNotFoundException("One or more roles were not found in this school");
        }
        return found;
    }

    public static String normalizePhone(String phone) {
        if (phone == null || phone.isBlank()) {
            return null;
        }
        try {
            return PhoneNumbers.normalize(phone);
        } catch (IllegalArgumentException e) {
            throw new BusinessRuleViolationException("PHONE_INVALID", "Enter a valid phone number.");
        }
    }
}
