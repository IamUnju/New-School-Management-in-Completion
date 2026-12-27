package com.schoolmanagement.core.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BaseEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.SchoolScoped;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/** A school (tenant). Its code appears in examination numbers, so it is short, upper-case and fixed. */
@Entity
@Table(schema = "core", name = "schools")
@AttributeOverride(name = "id", column = @Column(name = "school_id"))
@AuditedEntity
@Getter
public class School extends BaseEntity implements SchoolScoped {

    private static final Pattern CODE = Pattern.compile("^[A-Z0-9]{2,20}$");

    @Column(name = "school_code", nullable = false, unique = true, updatable = false)
    private String code;

    @Column(name = "school_name", nullable = false)
    private String name;

    @Column(name = "registration_number")
    private String registrationNumber;

    @Column(name = "school_type")
    private String schoolType;

    @Column(name = "email")
    private String email;

    @Column(name = "phone")
    private String phone;

    @Column(name = "address")
    private String address;

    @Column(name = "logo_url")
    private String logoUrl;

    @Column(name = "country_code", nullable = false)
    private String countryCode;

    @Column(name = "currency_code", nullable = false)
    private String currencyCode;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected School() {
    }

    public static School register(String code, SchoolDetails details, String currencyCode, OffsetDateTime now) {
        String normalized = normalizeCode(code);
        School school = new School();
        school.code = normalized;
        school.countryCode = "TZ";
        school.currencyCode = currencyCode == null || currencyCode.isBlank() ? "TZS" : currencyCode.trim().toUpperCase(Locale.ROOT);
        school.active = true;
        school.createdAt = now;
        school.update(details);
        return school;
    }

    public static String normalizeCode(String code) {
        String normalized = code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
        if (!CODE.matcher(normalized).matches()) {
            throw new BusinessRuleViolationException("SCHOOL_CODE_INVALID",
                    "School code must be 2–20 letters or digits (it appears in examination numbers).");
        }
        return normalized;
    }

    public void update(SchoolDetails details) {
        if (details.name() == null || details.name().isBlank()) {
            throw new IllegalArgumentException("School name is required");
        }
        this.name = details.name().trim();
        this.registrationNumber = blankToNull(details.registrationNumber());
        this.schoolType = details.schoolType() == null ? null : details.schoolType().name();
        this.email = blankToNull(details.email());
        this.phone = blankToNull(details.phone());
        this.address = blankToNull(details.address());
    }

    public void changeLogo(String storageKey) {
        this.logoUrl = storageKey;
    }

    public void suspend() {
        this.active = false;
    }

    public void reactivate() {
        this.active = true;
    }

    @Override
    public UUID owningSchoolId() {
        return getId();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /** Editable school details. Phone is already normalised to E.164 (or null). */
    public record SchoolDetails(String name, String registrationNumber, SchoolType schoolType, String email,
                                String phone, String address) {
    }

    public enum SchoolType {
        GOVERNMENT,
        PRIVATE,
        FAITH_BASED,
        COMMUNITY
    }
}
