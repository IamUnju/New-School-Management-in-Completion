package com.schoolmanagement.students.application.dto.response;

import java.time.LocalDate;
import java.util.UUID;

public record DisciplinaryRecordResponse(UUID id, LocalDate incidentDate, String description, String actionTaken) {
}
