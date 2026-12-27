package com.schoolmanagement.students.application.dto.response;

import java.util.UUID;

public record GuardianResponse(UUID id, String firstName, String lastName, String phone, String email,
                               String occupation, String address, boolean hasPortalAccount, long studentCount) {
}
