package com.schoolmanagement.hr.application.dto.response;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public record EmployeeResponse(UUID id, String employeeNumber, String firstName, String middleName, String lastName,
                               String fullName, String gender, LocalDate dateOfBirth, String phone, String email,
                               UUID departmentId, String departmentName, UUID positionId, String positionName,
                               LocalDate employmentDate, String status, boolean hasLogin, OffsetDateTime createdAt,
                               Teacher teacher, String bankName, String bankAccountNumber, String tinNumber,
                               String nssfNumber) {

    public record Teacher(String registrationNumber, String specialization, Integer maxPeriodsPerWeek) {
    }
}
