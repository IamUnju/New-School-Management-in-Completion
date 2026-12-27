package com.schoolmanagement.students.application.port;

import java.util.UUID;

/** Creates portal login accounts (implemented with the identity module's public API). */
public interface PortalAccountPort {

    /** Parent account with the Parent role; the parent signs in with phone + SMS code. Returns the user id. */
    UUID createParentAccount(String username, String phone, String email, String firstName, String lastName);

    /** Student account with the Student role and the given initial password. Returns the user id. */
    UUID createStudentAccount(String username, String password, String firstName, String lastName);
}
