package com.schoolmanagement.identity.application.usecase;

import com.schoolmanagement.identity.DefaultRole;
import com.schoolmanagement.identity.domain.model.Permission;
import com.schoolmanagement.identity.domain.model.Role;
import com.schoolmanagement.identity.domain.repository.PermissionRepository;
import com.schoolmanagement.identity.domain.repository.RoleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Creates the default roles of a school with their permissions. Idempotent: existing roles are kept. */
@Service
public class ProvisionSchoolRolesUseCase {

    private final RoleRepository roles;
    private final PermissionRepository permissions;

    public ProvisionSchoolRolesUseCase(RoleRepository roles, PermissionRepository permissions) {
        this.roles = roles;
        this.permissions = permissions;
    }

    @Transactional
    public void provision(UUID schoolId) {
        Set<String> existing = roles.findBySchoolIdAndNameIn(schoolId,
                        Arrays.stream(DefaultRole.values()).map(DefaultRole::roleName).toList())
                .stream().map(Role::getName).collect(Collectors.toSet());
        List<Permission> schoolLevel = permissions.findAllExcludingModules(DefaultRole.PLATFORM_MODULES);
        for (DefaultRole defaultRole : DefaultRole.values()) {
            if (existing.contains(defaultRole.roleName())) {
                continue;
            }
            List<Permission> granted = defaultRole.allSchoolPermissions()
                    ? schoolLevel.stream().filter(p -> !DefaultRole.SELF_SERVICE.contains(p.getCode())).toList()
                    : schoolLevel.stream().filter(p -> defaultRole.permissions().contains(p.getCode())).toList();
            roles.save(Role.createForSchool(schoolId, defaultRole.roleName(), defaultRole.description(), granted));
        }
    }
}
