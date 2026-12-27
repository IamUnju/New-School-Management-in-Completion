package com.schoolmanagement.students.application.dto.response;

import java.time.LocalDate;
import java.util.UUID;

/** Row of the student list, with the enrollment of the selected (default: current) year. */
public record StudentListItem(UUID id, String admissionNumber, String firstName, String middleName, String lastName,
                              String fullName, String gender, LocalDate dateOfBirth, String status, boolean hasPhoto,
                              UUID classId, String className, String enrollmentStatus, Boolean boarder,
                              String primaryContactName, String primaryContactPhone) {
}
