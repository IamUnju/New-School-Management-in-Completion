package com.schoolmanagement.core.infrastructure.adapter;

import com.schoolmanagement.core.domain.repository.SchoolRepository;
import com.schoolmanagement.identity.IdentitySchoolDirectory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

/** Gives the identity module school names and status without identity depending on core. */
@Component
class CoreSchoolDirectory implements IdentitySchoolDirectory {

    private final SchoolRepository schools;

    CoreSchoolDirectory(SchoolRepository schools) {
        this.schools = schools;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SchoolEntry> findSchool(UUID schoolId) {
        return schools.findById(schoolId)
                .map(school -> new SchoolEntry(school.getId(), school.getCode(), school.getName(), school.isActive()));
    }
}
