package com.schoolmanagement.timetable.application.usecase;

import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.timetable.application.dto.response.VersionResponse;
import com.schoolmanagement.timetable.domain.model.TimetableVersion;
import com.schoolmanagement.timetable.domain.model.VersionStatus;
import com.schoolmanagement.timetable.domain.repository.TimetableEntryRepository;
import com.schoolmanagement.timetable.domain.repository.TimetableVersionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Timetable versions: list, rename, delete drafts and publish (one published timetable per term). */
@Service
public class ManageVersionsUseCase {

    private final TimetableVersionRepository versions;
    private final TimetableEntryRepository entries;
    private final Clock clock;

    public ManageVersionsUseCase(TimetableVersionRepository versions, TimetableEntryRepository entries, Clock clock) {
        this.versions = versions;
        this.entries = entries;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<VersionResponse> list(UUID academicYearId) {
        return versions.search(academicYearId).stream().map(this::respond).toList();
    }

    @Transactional(readOnly = true)
    public VersionResponse get(UUID id) {
        return respond(require(id));
    }

    @Transactional
    public VersionResponse rename(UUID id, String name) {
        TimetableVersion version = require(id);
        version.rename(name);
        return respond(version);
    }

    @Transactional
    public void delete(UUID id) {
        TimetableVersion version = require(id);
        version.requireDraft();
        versions.delete(version);
    }

    /** Publishes a draft; the timetable published before for the same term is archived. */
    @Transactional
    public VersionResponse publish(UUID id) {
        TimetableVersion version = versions.lockById(id).orElseThrow(() -> new ResourceNotFoundException("Timetable", id));
        version.requireDraft();
        versions.findByStatus(version.getAcademicYearId(), version.getTermId(), VersionStatus.PUBLISHED)
                .forEach(TimetableVersion::archive);
        versions.flush();
        version.publish(OffsetDateTime.now(clock));
        return respond(version);
    }

    /** The published timetable of a term (or of the year when no term is given). */
    @Transactional(readOnly = true)
    public Optional<TimetableVersion> published(UUID academicYearId, UUID termId) {
        return versions.findByStatus(academicYearId, termId, VersionStatus.PUBLISHED).stream().findFirst();
    }

    TimetableVersion require(UUID id) {
        return versions.findById(id).orElseThrow(() -> new ResourceNotFoundException("Timetable", id));
    }

    VersionResponse respond(TimetableVersion v) {
        TenantContext.requireSchoolId();
        return new VersionResponse(v.getId(), v.getAcademicYearId(), v.getTermId(), v.getName(), v.getStatus().name(),
                v.getGeneratedAt(), v.getPublishedAt(), v.getSolverScore(), v.getUnassignedLessons(),
                entries.countForVersion(v.getId()));
    }
}
