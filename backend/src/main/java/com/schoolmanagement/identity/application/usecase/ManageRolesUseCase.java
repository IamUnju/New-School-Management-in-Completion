package com.schoolmanagement.identity.application.usecase;

import com.schoolmanagement.audit.AuditAction;
import com.schoolmanagement.audit.AuditActivity;
import com.schoolmanagement.audit.AuditApi;
import com.schoolmanagement.identity.application.UserLookup;
import com.schoolmanagement.identity.application.dto.request.RoleRequest;
import com.schoolmanagement.identity.application.dto.response.PermissionResponse;
import com.schoolmanagement.identity.application.dto.response.RoleResponse;
import com.schoolmanagement.identity.application.mapper.IdentityMapper;
import com.schoolmanagement.identity.domain.model.Permission;
import com.schoolmanagement.identity.domain.model.Role;
import com.schoolmanagement.identity.domain.repository.PermissionRepository;
import com.schoolmanagement.identity.domain.repository.RoleRepository;
import com.schoolmanagement.identity.domain.service.RoleAssignmentPolicy;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.security.AuthenticatedUser;
import com.schoolmanagement.shared.security.CurrentUser;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

/** Roles of the current school and the permission catalogue. Permission changes are audited. */
@Service
public class ManageRolesUseCase {

    private final RoleRepository roles;
    private final PermissionRepository permissions;
    private final UserLookup lookup;
    private final IdentityMapper mapper;
    private final AuditApi audit;

    public ManageRolesUseCase(RoleRepository roles, PermissionRepository permissions, UserLookup lookup,
                              IdentityMapper mapper, AuditApi audit) {
        this.roles = roles;
        this.permissions = permissions;
        this.lookup = lookup;
        this.mapper = mapper;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<RoleResponse> list() {
        return roles.findBySchoolIdOrderByNameAsc(TenantContext.requireSchoolId()).stream().map(mapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<PermissionResponse> permissionCatalogue() {
        return permissions.findAllByOrderByModuleNameAscCodeAsc().stream().map(mapper::toResponse).toList();
    }

    @Transactional
    public RoleResponse create(RoleRequest request) {
        UUID schoolId = TenantContext.requireSchoolId();
        if (roles.existsBySchoolIdAndNameIgnoreCase(schoolId, request.name().trim())) {
            throw new BusinessRuleViolationException("ROLE_EXISTS", "A role with this name already exists.");
        }
        List<Permission> granted = resolve(request.permissionCodes());
        RoleAssignmentPolicy.checkGrantable(CurrentUser.require(), granted);
        Role role = roles.save(Role.createForSchool(schoolId, request.name(), request.description(), granted));
        auditPermissions(role, Set.of());
        return mapper.toResponse(role);
    }

    @Transactional
    public RoleResponse update(UUID roleId, RoleRequest request) {
        AuthenticatedUser actor = CurrentUser.require();
        Role role = lookup.roleInCurrentSchool(roleId);
        if (roles.existsBySchoolIdAndNameIgnoreCaseAndIdNot(role.getSchoolId(), request.name().trim(), roleId)) {
            throw new BusinessRuleViolationException("ROLE_EXISTS", "A role with this name already exists.");
        }
        List<Permission> granted = resolve(request.permissionCodes());
        Set<String> before = role.permissionCodes();
        // only permissions being added must be held by the actor; removing is always allowed
        RoleAssignmentPolicy.checkGrantable(actor, granted.stream().filter(p -> !before.contains(p.getCode())).toList());
        if (actor.roles().contains(role.getName()) && !actor.superAdministrator()
                && !granted.stream().map(Permission::getCode).collect(Collectors.toSet()).containsAll(before)) {
            throw new BusinessRuleViolationException("SELF_CHANGE", "You cannot remove permissions from a role you hold.");
        }
        role.rename(request.name(), request.description());
        role.replacePermissions(granted);
        auditPermissions(role, before);
        return mapper.toResponse(role);
    }

    @Transactional
    public void delete(UUID roleId) {
        Role role = lookup.roleInCurrentSchool(roleId);
        if (roles.countUsersWithRole(roleId) > 0) {
            throw new BusinessRuleViolationException("ROLE_IN_USE", "This role is assigned to users. Remove it from them first.");
        }
        auditPermissions(role, role.permissionCodes());
        roles.delete(role);
    }

    private List<Permission> resolve(Set<String> codes) {
        List<Permission> found = permissions.findByCodeIn(codes);
        if (found.size() != codes.size()) {
            Set<String> known = found.stream().map(Permission::getCode).collect(Collectors.toSet());
            throw new BusinessRuleViolationException("UNKNOWN_PERMISSION", "Unknown permission codes: "
                    + codes.stream().filter(code -> !known.contains(code)).collect(Collectors.toCollection(TreeSet::new)));
        }
        return found;
    }

    private void auditPermissions(Role role, Set<String> before) {
        audit.record(new AuditActivity(role.getSchoolId(), CurrentUser.findUserId().orElse(null), AuditAction.UPDATE,
                "identity", "RolePermissions", role.getId(), Map.of("permissions", new TreeSet<>(before)),
                Map.of("permissions", new TreeSet<>(role.permissionCodes()))));
    }
}
