package com.schoolmanagement.core.application.dto.response;

import java.time.LocalDate;
import java.util.UUID;

public record TermResponse(UUID id, String name, int termNumber, LocalDate startDate, LocalDate endDate, String status) {
}
