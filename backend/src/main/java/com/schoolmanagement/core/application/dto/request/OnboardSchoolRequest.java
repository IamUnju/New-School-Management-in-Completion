package com.schoolmanagement.core.application.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Set;

/** Everything the setup wizard collects to register a school in one transaction. */
public record OnboardSchoolRequest(
        @NotBlank @Pattern(regexp = "[A-Za-z0-9]{2,20}", message = "2–20 letters or digits") String schoolCode,
        @NotNull @Valid SchoolDetailsRequest school,
        @Pattern(regexp = "[A-Za-z]{3}", message = "ISO currency code") String currencyCode,
        @NotEmpty Set<@Pattern(regexp = "PRE_PRIMARY|PRIMARY|O_LEVEL|A_LEVEL") String> educationLevels,
        @Size(max = 20) List<@NotBlank @Size(max = 50) String> streams,
        @Valid AcademicYearRequest academicYear,
        @Size(max = 6) List<@Valid TermRequest> terms,
        @NotNull @Valid Administrator administrator) {

    public record Administrator(
            @NotBlank @Size(min = 3, max = 50) @Pattern(regexp = "[A-Za-z0-9._-]+") String username,
            @Email @Size(max = 150) String email,
            @Size(max = 30) String phone,
            @NotBlank @Size(max = 100) String firstName,
            @NotBlank @Size(max = 100) String lastName,
            @NotBlank @Size(min = 8, max = 128) String password) {
    }
}
