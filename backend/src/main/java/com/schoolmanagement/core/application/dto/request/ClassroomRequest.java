package com.schoolmanagement.core.application.dto.request;

import com.schoolmanagement.core.domain.model.Classroom;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ClassroomRequest(@NotBlank @Size(max = 100) String name,
                               @NotBlank @Size(max = 30) String code,
                               Classroom.RoomType roomType,
                               @Min(1) @Max(2000) Integer capacity) {
}
