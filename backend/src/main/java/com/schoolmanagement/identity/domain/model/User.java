package com.schoolmanagement.identity.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BaseEntity;
import com.schoolmanagement.shared.domain.SchoolScoped;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * A login account. {@code schoolId == null} only for Super Administrators. Accounts are never deleted
 * (audit rows reference them); they are deactivated instead.
 */
@Entity
@Table(schema = "identity", name = "users")
@AttributeOverride(name = "id", column = @Column(name = "user_id"))
@AuditedEntity(ignore = "passwordHash")
@Getter
public class User extends BaseEntity implements SchoolScoped {

    @Column(name = "school_id", updatable = false)
    private UUID schoolId;

    @Column(name = "username", nullable = false, unique = true)
    private String username;

    @Column(name = "email", unique = true)
    private String email;

    @Column(name = "phone")
    private String phone;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(name = "last_login_at")
    private OffsetDateTime lastLoginAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @OneToOne(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private UserProfile profile;

    @ManyToMany
    @JoinTable(schema = "identity", name = "user_roles",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id"))
    private Set<Role> roles = new HashSet<>();

    protected User() {
    }

    /**
     * @param phone already normalised to E.164 (or null)
     */
    public static User create(UUID schoolId, String username, String email, String phone, String passwordHash,
                              String firstName, String lastName, OffsetDateTime now) {
        User user = new User();
        user.schoolId = schoolId;
        user.username = normalizeUsername(username);
        user.email = normalizeEmail(email);
        user.phone = phone;
        user.passwordHash = passwordHash;
        user.active = true;
        user.createdAt = now;
        user.profile = new UserProfile(user, firstName, lastName);
        return user;
    }

    public static String normalizeUsername(String username) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username is required");
        }
        return username.trim().toLowerCase(Locale.ROOT);
    }

    public static String normalizeEmail(String email) {
        return email == null || email.isBlank() ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    public void updateContact(String newEmail, String newPhone) {
        this.email = normalizeEmail(newEmail);
        this.phone = newPhone;
    }

    public void rename(String firstName, String lastName) {
        profile.rename(firstName, lastName);
    }

    public void changePasswordHash(String newPasswordHash) {
        this.passwordHash = newPasswordHash;
    }

    public void recordLogin(OffsetDateTime when) {
        this.lastLoginAt = when;
    }

    public void activate() {
        this.active = true;
    }

    public void deactivate() {
        this.active = false;
    }

    public void replaceRoles(Collection<Role> newRoles) {
        roles.clear();
        roles.addAll(newRoles);
    }

    public boolean isSuperAdministratorCandidate() {
        return schoolId == null;
    }

    public Set<String> permissionCodes() {
        return roles.stream().flatMap(role -> role.getPermissions().stream())
                .map(Permission::getCode).collect(Collectors.toUnmodifiableSet());
    }

    public Set<String> roleNames() {
        return roles.stream().map(Role::getName).collect(Collectors.toUnmodifiableSet());
    }

    public String displayName() {
        String name = profile == null ? null : profile.displayName();
        return name == null ? username : name;
    }

    @Override
    public UUID owningSchoolId() {
        return schoolId;
    }
}
