package com.schoolmanagement.students.application.dto.response;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record StudentProfileResponse(UUID id, String admissionNumber, String firstName, String middleName,
                                     String lastName, String fullName, String gender, LocalDate dateOfBirth,
                                     String nationality, LocalDate admissionDate, String status, boolean hasPhoto,
                                     boolean hasPortalAccount, OffsetDateTime createdAt, AddressResponse address,
                                     EnrollmentResponse currentEnrollment, List<GuardianLinkResponse> guardians) {
}
