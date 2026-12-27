package com.schoolmanagement.students.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.SchoolTime;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * A student of a school. Aggregate root for guardians links, address, documents, medical and
 * disciplinary records (child tables without school_id are always reached through the student).
 */
@Entity
@Table(schema = "students", name = "students")
@AttributeOverride(name = "id", column = @Column(name = "student_id"))
@AuditedEntity
@Getter
public class Student extends TenantOwnedEntity {

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "admission_number", nullable = false, updatable = false)
    private String admissionNumber;

    @Column(name = "first_name", nullable = false)
    private String firstName;

    @Column(name = "middle_name")
    private String middleName;

    @Column(name = "last_name", nullable = false)
    private String lastName;

    @Enumerated(EnumType.STRING)
    @Column(name = "gender")
    private Gender gender;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(name = "nationality")
    private String nationality;

    @Column(name = "admission_date")
    private LocalDate admissionDate;

    /** Storage key of the photo (never a URL). */
    @Column(name = "profile_photo")
    private String profilePhoto;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private StudentStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @OneToMany(mappedBy = "student", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<StudentGuardian> guardians = new ArrayList<>();

    @OneToMany(mappedBy = "student", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<StudentAddress> addresses = new ArrayList<>();

    protected Student() {
    }

    public Student(String admissionNumber, PersonalDetails details, LocalDate admissionDate) {
        if (admissionNumber == null || admissionNumber.isBlank() || admissionNumber.length() > 50) {
            throw new BusinessRuleViolationException("ADMISSION_NUMBER", "Admission number must be 1–50 characters.");
        }
        this.admissionNumber = admissionNumber.trim();
        this.admissionDate = admissionDate;
        this.status = StudentStatus.ACTIVE;
        updateDetails(details);
    }

    @PrePersist
    void prePersistStudent() {
        if (createdAt == null) {
            createdAt = OffsetDateTime.now();
        }
    }

    /** Name, gender, birth date and nationality. */
    public record PersonalDetails(String firstName, String middleName, String lastName, Gender gender,
                                  LocalDate dateOfBirth, String nationality) {
    }

    public void updateDetails(PersonalDetails details) {
        this.firstName = requireName(details.firstName(), "First name");
        this.lastName = requireName(details.lastName(), "Last name");
        this.middleName = blankToNull(details.middleName());
        this.gender = details.gender();
        if (details.dateOfBirth() != null && details.dateOfBirth().isAfter(SchoolTime.today())) {
            throw new BusinessRuleViolationException("DATE_OF_BIRTH", "Date of birth cannot be in the future.");
        }
        this.dateOfBirth = details.dateOfBirth();
        this.nationality = blankToNull(details.nationality());
    }

    public void changeAdmissionDate(LocalDate date) {
        this.admissionDate = date;
    }

    public String fullName() {
        return middleName == null ? firstName + " " + lastName : firstName + " " + middleName + " " + lastName;
    }

    // ---- status

    public void changeStatus(StudentStatus newStatus) {
        if (newStatus == null || newStatus == status) {
            return;
        }
        if (status == StudentStatus.GRADUATED && newStatus != StudentStatus.ACTIVE) {
            throw new BusinessRuleViolationException("STUDENT_GRADUATED", "A graduated student can only be re-admitted.");
        }
        this.status = newStatus;
    }

    public void requireActive() {
        if (status != StudentStatus.ACTIVE) {
            throw new BusinessRuleViolationException("STUDENT_NOT_ACTIVE",
                    fullName() + " is " + status.name().toLowerCase().replace('_', ' ') + ".");
        }
    }

    // ---- photo and portal account

    public void changePhoto(String storageKey) {
        this.profilePhoto = storageKey;
    }

    public void linkUserAccount(UUID newUserId) {
        if (userId != null) {
            throw new BusinessRuleViolationException("PORTAL_ACCOUNT_EXISTS", "The student already has a portal account.");
        }
        this.userId = newUserId;
    }

    // ---- address (one current address per student)

    public Optional<StudentAddress> currentAddress() {
        return addresses.isEmpty() ? Optional.empty() : Optional.of(addresses.getFirst());
    }

    public void changeAddress(String address, String region, String district, String ward) {
        boolean empty = blankToNull(address) == null && blankToNull(region) == null
                && blankToNull(district) == null && blankToNull(ward) == null;
        if (empty) {
            addresses.clear();
            return;
        }
        currentAddress().ifPresentOrElse(current -> current.update(address, region, district, ward),
                () -> addresses.add(new StudentAddress(this, address, region, district, ward)));
    }

    // ---- guardians

    public List<StudentGuardian> getGuardians() {
        return Collections.unmodifiableList(guardians);
    }

    public Optional<StudentGuardian> guardianLink(UUID guardianId) {
        return guardians.stream().filter(link -> guardianId.equals(link.getGuardian().getId())).findFirst();
    }

    public Optional<StudentGuardian> primaryContact() {
        return guardians.stream().filter(StudentGuardian::isPrimaryContact).findFirst();
    }

    /**
     * Links a guardian. The first guardian becomes the primary contact automatically. Making another
     * guardian primary is done with {@link #clearPrimaryContact()} + flush + {@link StudentGuardian#makePrimary()}
     * because of the one-primary-contact unique index.
     */
    public StudentGuardian linkGuardian(Guardian guardian, Relationship relationship, boolean feeResponsible) {
        if (getSchoolId() != null && guardian.getSchoolId() != null && !guardian.getSchoolId().equals(getSchoolId())) {
            throw new BusinessRuleViolationException("GUARDIAN_OTHER_SCHOOL", "The guardian belongs to another school.");
        }
        if (guardianLink(guardian.getId()).isPresent()) {
            throw new BusinessRuleViolationException("GUARDIAN_ALREADY_LINKED",
                    guardian.fullName() + " is already a guardian of " + fullName() + ".");
        }
        StudentGuardian link = new StudentGuardian(this, guardian, relationship, guardians.isEmpty(), feeResponsible);
        guardians.add(link);
        return link;
    }

    public void unlinkGuardian(UUID guardianId) {
        StudentGuardian link = guardianLink(guardianId).orElseThrow(() -> new BusinessRuleViolationException(
                "GUARDIAN_NOT_LINKED", "The guardian is not linked to this student."));
        if (link.isPrimaryContact() && guardians.size() > 1) {
            throw new BusinessRuleViolationException("PRIMARY_CONTACT_REQUIRED",
                    "Make another guardian the primary contact before removing this one.");
        }
        guardians.remove(link);
    }

    /** Returns true when a primary contact was cleared (the caller must flush before setting a new one). */
    public boolean clearPrimaryContact() {
        Optional<StudentGuardian> current = primaryContact();
        current.ifPresent(StudentGuardian::clearPrimary);
        return current.isPresent();
    }

    private static String requireName(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new BusinessRuleViolationException("NAME_REQUIRED", label + " is required.");
        }
        String trimmed = value.trim();
        if (trimmed.length() > 100) {
            throw new BusinessRuleViolationException("NAME_TOO_LONG", label + " is longer than 100 characters.");
        }
        return trimmed;
    }

    static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
