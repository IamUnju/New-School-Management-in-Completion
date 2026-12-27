package com.schoolmanagement.identity.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BaseEntity;
import com.schoolmanagement.shared.domain.SchoolScoped;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import lombok.Getter;

import java.util.Collection;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** A named set of permissions. {@code schoolId == null} marks a system role (Super Administrator). */
@Entity
@Table(schema = "identity", name = "roles")
@AttributeOverride(name = "id", column = @Column(name = "role_id"))
@AuditedEntity
@Getter
public class Role extends BaseEntity implements SchoolScoped {

    @Column(name = "school_id", updatable = false)
    private UUID schoolId;

    @Column(name = "role_name", nullable = false)
    private String name;

    @Column(name = "description")
    private String description;

    @ManyToMany
    @JoinTable(schema = "identity", name = "role_permissions",
            joinColumns = @JoinColumn(name = "role_id"),
            inverseJoinColumns = @JoinColumn(name = "permission_id"))
    private Set<Permission> permissions = new HashSet<>();

    protected Role() {
    }

    public static Role createForSchool(UUID schoolId, String name, String description, Collection<Permission> permissions) {
        Role role = new Role();
        role.schoolId = Objects.requireNonNull(schoolId, "schoolId");
        role.rename(name, description);
        role.replacePermissions(permissions);
        return role;
    }

    public boolean isSystemRole() {
        return schoolId == null;
    }

    public void rename(String newName, String newDescription) {
        if (newName == null || newName.isBlank()) {
            throw new IllegalArgumentException("Role name is required");
        }
        this.name = newName.trim();
        this.description = newDescription == null || newDescription.isBlank() ? null : newDescription.trim();
    }

    public void replacePermissions(Collection<Permission> newPermissions) {
        permissions.clear();
        permissions.addAll(newPermissions);
    }

    public Set<String> permissionCodes() {
        return permissions.stream().map(Permission::getCode).collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public UUID owningSchoolId() {
        return schoolId;
    }
}
