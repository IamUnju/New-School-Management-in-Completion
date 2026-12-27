package com.schoolmanagement.examinations.application.dto.request;

import com.schoolmanagement.examinations.domain.model.ExaminationStatus;
import jakarta.validation.constraints.NotNull;

public record ExaminationStatusRequest(@NotNull ExaminationStatus status) {
}
