package com.schoolmanagement.students.application.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

/**
 * Admission: student details, the class of the current (or given) year, address and at least one guardian.
 * {@code admissionNumber} is optional: leave it empty to generate {SCHOOL}/{YEAR}/{NNNN}.
 */
public record AdmitStudentRequest(
        @Valid @NotNull StudentDetailsRequest student,
        @Size(max = 50) @Pattern(regexp = "^[A-Za-z0-9/_.-]*$", message = "letters, digits and / _ . - only")
        String admissionNumber,
        @NotNull UUID classId,
        Boolean boarder,
        @Valid AddressRequest address,
        @Valid @NotEmpty @Size(max = 6) List<GuardianLinkRequest> guardians) {

    public boolean isBoarder() {
        return Boolean.TRUE.equals(boarder);
    }
}
