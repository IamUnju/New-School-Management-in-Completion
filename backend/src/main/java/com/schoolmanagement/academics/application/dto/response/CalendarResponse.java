package com.schoolmanagement.academics.application.dto.response;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record CalendarResponse(UUID id, UUID academicYearId, String name, String status, List<Item> items) {

    public record Item(UUID id, UUID termId, String title, LocalDate startDate, LocalDate endDate, String activityType) {
    }
}
