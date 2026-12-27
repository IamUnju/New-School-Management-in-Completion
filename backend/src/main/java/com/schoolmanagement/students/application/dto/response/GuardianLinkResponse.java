package com.schoolmanagement.students.application.dto.response;

import java.util.UUID;

/** A guardian as seen from one student. */
public record GuardianLinkResponse(UUID linkId, UUID guardianId, String firstName, String lastName, String phone,
                                   String email, String occupation, String address, String relationship,
                                   boolean primaryContact, boolean feeResponsible, boolean hasPortalAccount) {
}
