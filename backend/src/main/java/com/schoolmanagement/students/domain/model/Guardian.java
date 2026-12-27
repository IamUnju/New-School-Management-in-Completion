package com.schoolmanagement.students.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.PhoneNumbers;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;

import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/** A parent or guardian. One guardian can be linked to several students (siblings). */
@Entity
@Table(schema = "students", name = "guardians")
@AttributeOverride(name = "id", column = @Column(name = "guardian_id"))
@AuditedEntity
@Getter
public class Guardian extends TenantOwnedEntity {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "first_name", nullable = false)
    private String firstName;

    @Column(name = "last_name", nullable = false)
    private String lastName;

    /** E.164 (+255...). */
    @Column(name = "phone", nullable = false)
    private String phone;

    @Column(name = "email")
    private String email;

    @Column(name = "occupation")
    private String occupation;

    @Column(name = "address")
    private String address;

    protected Guardian() {
    }

    public Guardian(Details details) {
        update(details);
    }

    public record Details(String firstName, String lastName, String phone, String email, String occupation,
                          String address) {
    }

    public void update(Details details) {
        if (details.firstName() == null || details.firstName().isBlank()
                || details.lastName() == null || details.lastName().isBlank()) {
            throw new BusinessRuleViolationException("NAME_REQUIRED", "Guardian first and last name are required.");
        }
        this.firstName = details.firstName().trim();
        this.lastName = details.lastName().trim();
        try {
            this.phone = PhoneNumbers.normalize(details.phone());
        } catch (IllegalArgumentException e) {
            throw new BusinessRuleViolationException("INVALID_PHONE", "Guardian phone number is not valid.");
        }
        String normalizedEmail = Student.blankToNull(details.email());
        if (normalizedEmail != null && !EMAIL.matcher(normalizedEmail).matches()) {
            throw new BusinessRuleViolationException("INVALID_EMAIL", "Guardian email is not valid.");
        }
        this.email = normalizedEmail == null ? null : normalizedEmail.toLowerCase(Locale.ROOT);
        this.occupation = Student.blankToNull(details.occupation());
        this.address = Student.blankToNull(details.address());
    }

    public String fullName() {
        return firstName + " " + lastName;
    }

    public void linkUserAccount(UUID newUserId) {
        if (userId != null) {
            throw new BusinessRuleViolationException("PORTAL_ACCOUNT_EXISTS", "The guardian already has a portal account.");
        }
        this.userId = newUserId;
    }
}
