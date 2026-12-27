package com.schoolmanagement.students.application.dto.request;

import com.schoolmanagement.students.domain.model.Relationship;
import jakarta.validation.constraints.NotNull;

public record UpdateGuardianLinkRequest(@NotNull Relationship relationship, Boolean primaryContact,
                                        Boolean feeResponsible) {

    public boolean primary() {
        return Boolean.TRUE.equals(primaryContact);
    }

    public boolean feePayer() {
        return Boolean.TRUE.equals(feeResponsible);
    }
}
