package com.schoolmanagement.hr.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.PhoneNumbers;
import com.schoolmanagement.shared.domain.SchoolTime;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/** A worker of the school, teaching or non-teaching. Teachers also have a {@link TeacherProfile}. */
@Entity
@Table(schema = "hr", name = "employees")
@AttributeOverride(name = "id", column = @Column(name = "employee_id"))
@AuditedEntity
@Getter
public class Employee extends TenantOwnedEntity {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "employee_number", nullable = false, updatable = false)
    private String employeeNumber;

    @Column(name = "first_name", nullable = false)
    private String firstName;

    @Column(name = "middle_name")
    private String middleName;

    @Column(name = "last_name", nullable = false)
    private String lastName;

    @Column(name = "gender")
    private String gender;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(name = "phone")
    private String phone;

    @Column(name = "email")
    private String email;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private Department department;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "position_id")
    private JobPosition position;

    @Column(name = "employment_date")
    private LocalDate employmentDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "employment_status", nullable = false)
    private EmploymentStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "bank_name")
    private String bankName;

    @Column(name = "bank_account_number")
    private String bankAccountNumber;

    @Column(name = "tin_number")
    private String tinNumber;

    @Column(name = "nssf_number")
    private String nssfNumber;

    @OneToOne(mappedBy = "employee", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private TeacherProfile teacherProfile;

    protected Employee() {
    }

    public record Details(String firstName, String middleName, String lastName, String gender, LocalDate dateOfBirth,
                          String phone, String email, Department department, JobPosition position,
                          LocalDate employmentDate) {
    }

    public Employee(String employeeNumber, Details details) {
        this.employeeNumber = employeeNumber;
        this.status = EmploymentStatus.ACTIVE;
        update(details);
    }

    @PrePersist
    void prePersistEmployee() {
        if (createdAt == null) {
            createdAt = OffsetDateTime.now();
        }
    }

    public void update(Details d) {
        this.firstName = name(d.firstName(), "First name");
        this.lastName = name(d.lastName(), "Last name");
        this.middleName = blank(d.middleName());
        if (d.gender() != null && !d.gender().isBlank() && !d.gender().matches("MALE|FEMALE")) {
            throw new BusinessRuleViolationException("GENDER", "Gender must be MALE or FEMALE.");
        }
        this.gender = blank(d.gender());
        if (d.dateOfBirth() != null && d.dateOfBirth().isAfter(SchoolTime.today().minusYears(15))) {
            throw new BusinessRuleViolationException("DATE_OF_BIRTH", "An employee must be at least 15 years old.");
        }
        this.dateOfBirth = d.dateOfBirth();
        String rawPhone = blank(d.phone());
        try {
            this.phone = rawPhone == null ? null : PhoneNumbers.normalize(rawPhone);
        } catch (IllegalArgumentException e) {
            throw new BusinessRuleViolationException("INVALID_PHONE", "The phone number is not valid.");
        }
        String rawEmail = blank(d.email());
        if (rawEmail != null && !EMAIL.matcher(rawEmail).matches()) {
            throw new BusinessRuleViolationException("INVALID_EMAIL", "The email address is not valid.");
        }
        this.email = rawEmail == null ? null : rawEmail.toLowerCase(Locale.ROOT);
        this.department = d.department();
        this.position = d.position();
        this.employmentDate = d.employmentDate();
    }

    /** Bank account for salary payment and statutory identifiers (TIN for PAYE, NSSF membership number). */
    public void setPaymentDetails(String bank, String account, String tin, String nssf) {
        String cleanAccount = blank(account);
        if (cleanAccount != null && !cleanAccount.matches("[0-9A-Za-z -]{4,50}")) {
            throw new BusinessRuleViolationException("INVALID_ACCOUNT", "The bank account number is not valid.");
        }
        if (cleanAccount != null && blank(bank) == null) {
            throw new BusinessRuleViolationException("BANK_REQUIRED", "Give the bank of the account.");
        }
        this.bankName = blank(bank);
        this.bankAccountNumber = cleanAccount;
        this.tinNumber = blank(tin);
        this.nssfNumber = blank(nssf);
    }

    public boolean employed() {
        return status == EmploymentStatus.ACTIVE || status == EmploymentStatus.ON_LEAVE;
    }

    public String fullName() {
        return middleName == null ? firstName + " " + lastName : firstName + " " + middleName + " " + lastName;
    }

    public void changeStatus(EmploymentStatus newStatus) {
        this.status = newStatus;
    }

    public boolean isTeacher() {
        return teacherProfile != null;
    }

    public Optional<TeacherProfile> teacher() {
        return Optional.ofNullable(teacherProfile);
    }

    /** Creates or updates the teacher profile. */
    public TeacherProfile makeTeacher(String registrationNumber, String specialization, Integer maxPeriodsPerWeek) {
        if (teacherProfile == null) {
            teacherProfile = new TeacherProfile(this);
        }
        teacherProfile.update(registrationNumber, specialization, maxPeriodsPerWeek);
        return teacherProfile;
    }

    public void removeTeacherProfile() {
        teacherProfile = null;
    }

    public void linkUserAccount(UUID newUserId) {
        if (userId != null) {
            throw new BusinessRuleViolationException("LOGIN_EXISTS", fullName() + " already has a login account.");
        }
        this.userId = newUserId;
    }

    private static String name(String value, String label) {
        if (value == null || value.isBlank() || value.trim().length() > 100) {
            throw new BusinessRuleViolationException("NAME_REQUIRED", label + " is required (max 100 characters).");
        }
        return value.trim();
    }

    static String blank(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
