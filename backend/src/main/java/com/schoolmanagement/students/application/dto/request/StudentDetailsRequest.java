package com.schoolmanagement.students.application.dto.request;

import com.schoolmanagement.students.domain.model.Gender;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** Personal details of a student. */
public record StudentDetailsRequest(
        @NotBlank @Size(max = 100) String firstName,
        @Size(max = 100) String middleName,
        @NotBlank @Size(max = 100) String lastName,
        Gender gender,
        @Past LocalDate dateOfBirth,
        @Size(max = 100) String nationality,
        LocalDate admissionDate) {
}
