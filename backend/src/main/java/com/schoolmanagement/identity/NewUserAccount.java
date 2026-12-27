package com.schoolmanagement.identity;

import java.util.Set;
import java.util.UUID;

/** Command used by other modules (school onboarding, guardians, staff) to create a login account. */
public record NewUserAccount(UUID schoolId, String username, String email, String phone, String password,
                             String firstName, String lastName, Set<DefaultRole> roles) {
}
