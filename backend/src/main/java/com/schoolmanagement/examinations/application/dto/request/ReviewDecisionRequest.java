package com.schoolmanagement.examinations.application.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Decision on a number flagged after a reversal: KEEP or CANCEL (a reason is needed to cancel). */
public record ReviewDecisionRequest(@NotNull Decision decision, @Size(max = 1000) String reason) {

    public enum Decision {
        KEEP,
        CANCEL
    }
}
