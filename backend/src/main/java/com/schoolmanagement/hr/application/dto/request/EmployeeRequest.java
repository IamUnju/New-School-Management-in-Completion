package com.schoolmanagement.hr.application.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

/** Employee details; {@code teacher} creates or updates the teacher profile (null keeps it unchanged on update). */
public record EmployeeRequest(
        @NotBlank @Size(max = 100) String firstName,
        @Size(max = 100) String middleName,
        @NotBlank @Size(max = 100) String lastName,
        @Pattern(regexp = "MALE|FEMALE|") String gender,
        @Past LocalDate dateOfBirth,
        @Size(max = 30) String phone,
        @Email @Size(max = 150) String email,
        UUID departmentId,
        UUID positionId,
        LocalDate employmentDate,
        @Valid TeacherProfileRequest teacher,
        @Size(max = 100) String bankName,
        @Size(max = 50) String bankAccountNumber,
        @Size(max = 30) String tinNumber,
        @Size(max = 30) String nssfNumber) {
}
