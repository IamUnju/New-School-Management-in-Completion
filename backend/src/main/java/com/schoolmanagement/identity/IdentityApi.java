package com.schoolmanagement.identity;

import java.util.Optional;
import java.util.UUID;

/** Public API of the identity module. */
public interface IdentityApi {

    /** Creates the default roles of a school (idempotent). */
    void provisionDefaultRoles(UUID schoolId);

    /** Creates an active account with the given default roles of its school. Returns the new user id. */
    UUID createUserAccount(NewUserAccount account);

    Optional<UserAccountSummary> findUser(UUID userId);
}
