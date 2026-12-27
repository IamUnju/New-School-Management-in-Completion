package com.schoolmanagement.students.application.usecase;

import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.students.application.dto.request.GuardianRequest;
import com.schoolmanagement.students.domain.model.Guardian;
import com.schoolmanagement.students.domain.repository.GuardianRepository;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Finds or creates guardians. A new guardian whose phone and name match an existing guardian of the
 * school is reused (siblings share their parents) instead of creating a duplicate.
 */
@Component
class GuardianResolver {

    private final GuardianRepository guardians;

    GuardianResolver(GuardianRepository guardians) {
        this.guardians = guardians;
    }

    record Resolved(Guardian guardian, boolean created) {
    }

    Guardian require(UUID guardianId) {
        return guardians.findById(guardianId).orElseThrow(() -> new ResourceNotFoundException("Guardian", guardianId));
    }

    Resolved resolve(UUID guardianId, GuardianRequest request) {
        if (guardianId != null) {
            return new Resolved(require(guardianId), false);
        }
        Guardian candidate = new Guardian(toDetails(request));
        Optional<Guardian> existing = guardians.findByPhoneOrderByFirstNameAsc(candidate.getPhone()).stream()
                .filter(g -> sameName(g, candidate)).findFirst();
        if (existing.isPresent()) {
            return new Resolved(existing.get(), false);
        }
        return new Resolved(guardians.save(candidate), true);
    }

    static Guardian.Details toDetails(GuardianRequest r) {
        return new Guardian.Details(r.firstName(), r.lastName(), r.phone(), r.email(), r.occupation(), r.address());
    }

    static boolean sameName(Guardian a, Guardian b) {
        return a.getFirstName().toLowerCase(Locale.ROOT).equals(b.getFirstName().toLowerCase(Locale.ROOT))
                && a.getLastName().toLowerCase(Locale.ROOT).equals(b.getLastName().toLowerCase(Locale.ROOT));
    }
}
