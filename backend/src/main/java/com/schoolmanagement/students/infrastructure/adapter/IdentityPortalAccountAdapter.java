package com.schoolmanagement.students.infrastructure.adapter;

import com.schoolmanagement.identity.DefaultRole;
import com.schoolmanagement.identity.IdentityApi;
import com.schoolmanagement.identity.NewUserAccount;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.students.application.port.PortalAccountPort;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Set;
import java.util.UUID;

@Component
class IdentityPortalAccountAdapter implements PortalAccountPort {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final IdentityApi identity;

    IdentityPortalAccountAdapter(IdentityApi identity) {
        this.identity = identity;
    }

    @Override
    public UUID createParentAccount(String username, String phone, String email, String firstName, String lastName) {
        // Parents sign in with phone + SMS code; the password is random and never shown (they can reset it by SMS).
        return identity.createUserAccount(new NewUserAccount(TenantContext.requireSchoolId(), username, email, phone,
                randomPassword(), firstName, lastName, Set.of(DefaultRole.PARENT)));
    }

    @Override
    public UUID createStudentAccount(String username, String password, String firstName, String lastName) {
        return identity.createUserAccount(new NewUserAccount(TenantContext.requireSchoolId(), username, null, null,
                password, firstName, lastName, Set.of(DefaultRole.STUDENT)));
    }

    private static String randomPassword() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return "Pp9" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
