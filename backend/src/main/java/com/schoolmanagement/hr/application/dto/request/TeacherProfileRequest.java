package com.schoolmanagement.hr.application.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record TeacherProfileRequest(@Size(max = 100) String registrationNumber, @Size(max = 150) String specialization,
                                    @Min(1) @Max(60) Integer maxPeriodsPerWeek) {
}
