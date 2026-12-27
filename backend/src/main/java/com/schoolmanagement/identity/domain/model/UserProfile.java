package com.schoolmanagement.identity.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BaseEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;

@Entity
@Table(schema = "identity", name = "user_profiles")
@AttributeOverride(name = "id", column = @Column(name = "profile_id"))
@AuditedEntity
@Getter
public class UserProfile extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private User user;

    @Column(name = "first_name")
    private String firstName;

    @Column(name = "last_name")
    private String lastName;

    @Column(name = "profile_photo")
    private String profilePhoto;

    protected UserProfile() {
    }

    UserProfile(User user, String firstName, String lastName) {
        this.user = user;
        rename(firstName, lastName);
    }

    void rename(String newFirstName, String newLastName) {
        this.firstName = trimToNull(newFirstName);
        this.lastName = trimToNull(newLastName);
    }

    public void changePhoto(String storageKey) {
        this.profilePhoto = storageKey;
    }

    public String displayName() {
        String full = ((firstName == null ? "" : firstName) + " " + (lastName == null ? "" : lastName)).trim();
        return full.isEmpty() ? null : full;
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
