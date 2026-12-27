package com.schoolmanagement.accounting.application.usecase;

import com.schoolmanagement.identity.IdentityApi;
import com.schoolmanagement.identity.UserAccountSummary;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Display names of users, cached for the duration of one response. */
@Component
class UserNames {

    private final IdentityApi identity;

    UserNames(IdentityApi identity) {
        this.identity = identity;
    }

    Lookup lookup() {
        return new Lookup();
    }

    final class Lookup {
        private final Map<UUID, String> cache = new HashMap<>();

        String of(UUID userId) {
            if (userId == null) {
                return null;
            }
            return cache.computeIfAbsent(userId, id -> identity.findUser(id).map(UserAccountSummary::displayName).orElse(""));
        }
    }
}
