package com.schoolmanagement.academics.application.dto.request;

import com.schoolmanagement.academics.domain.model.AcademicCalendarItem;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record CalendarItemRequest(UUID termId, @NotBlank @Size(max = 200) String title, @NotNull LocalDate startDate,
                                  LocalDate endDate, @NotNull AcademicCalendarItem.ActivityType activityType) {
}
