package com.schoolmanagement.identity.infrastructure.adapter;

import com.schoolmanagement.audit.ApproverDirectory;
import com.schoolmanagement.identity.domain.model.Role;
import com.schoolmanagement.identity.domain.model.User;
import com.schoolmanagement.identity.domain.repository.RoleRepository;
import com.schoolmanagement.identity.domain.repository.UserRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Tells the approval engine (audit) who holds which role. */
@Component
@Transactional(readOnly = true)
class IdentityApproverDirectory implements ApproverDirectory {

    private final UserRepository users;
    private final RoleRepository roles;

    IdentityApproverDirectory(UserRepository users, RoleRepository roles) {
        this.users = users;
        this.roles = roles;
    }

    @Override
    public Set<UUID> roleIdsOf(UUID userId) {
        return users.findWithAuthorities(userId).map(u -> u.getRoles().stream().map(Role::getId).collect(Collectors.toSet()))
                .orElse(Set.of());
    }

    @Override
    public Optional<UUID> roleIdByName(UUID schoolId, String roleName) {
        return roles.findBySchoolIdAndNameIn(schoolId, List.of(roleName)).stream().map(Role::getId).findFirst();
    }

    @Override
    public Map<UUID, String> roleNames(Collection<UUID> roleIds) {
        return roleIds.isEmpty() ? Map.of() : roles.findAllById(roleIds).stream().collect(Collectors.toMap(Role::getId, Role::getName));
    }

    @Override
    public Optional<String> userName(UUID userId) {
        return users.findById(userId).map(User::displayName);
    }

    @Override
    public List<RoleRef> schoolRoles(UUID schoolId) {
        return roles.findBySchoolIdOrderByNameAsc(schoolId).stream().map(r -> new RoleRef(r.getId(), r.getName())).toList();
    }
}
