package com.schoolmanagement.students.application.dto.request;

import com.schoolmanagement.students.domain.model.Relationship;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/** Link an existing guardian ({@code guardianId}) or a new one ({@code guardian}) to a student. */
public record GuardianLinkRequest(
        UUID guardianId,
        @Valid GuardianRequest guardian,
        @NotNull Relationship relationship,
        Boolean primaryContact,
        Boolean feeResponsible) {

    public boolean primary() {
        return Boolean.TRUE.equals(primaryContact);
    }

    public boolean feePayer() {
        return Boolean.TRUE.equals(feeResponsible);
    }

    @AssertTrue(message = "give either guardianId or guardian")
    public boolean isExactlyOneGuardian() {
        return (guardianId == null) != (guardian == null);
    }
}
