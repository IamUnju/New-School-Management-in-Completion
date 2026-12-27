package com.schoolmanagement.core.application.dto.response;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record AcademicYearResponse(UUID id, String name, LocalDate startDate, LocalDate endDate, boolean current,
                                   String status, List<TermResponse> terms) {
}
