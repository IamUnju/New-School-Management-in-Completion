package com.schoolmanagement.timetable.application.usecase;

import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.timetable.application.dto.request.GenerateTimetableRequest;
import com.schoolmanagement.timetable.application.dto.response.GenerationJobResponse;
import com.schoolmanagement.timetable.application.port.TimetableProblem;
import com.schoolmanagement.timetable.application.port.TimetableSolverPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Generates a timetable in the background with the solver and saves the best result as a DRAFT version.
 * Progress is kept in memory per job; one generation at a time per school.
 */
@Service
public class GenerateTimetableUseCase {

    private static final Logger log = LoggerFactory.getLogger(GenerateTimetableUseCase.class);

    public enum Status {
        SOLVING,
        SAVING,
        COMPLETED,
        FAILED
    }

    private static final class Job {
        final UUID id;
        final UUID schoolId;
        final GenerateTimetableRequest request;
        final Instant startedAt;
        final int timeLimitSeconds;
        final int lessons;
        final List<String> warnings;
        volatile Status status = Status.SOLVING;
        volatile String bestScore;
        volatile UUID versionId;
        volatile Integer unassigned;
        volatile String message;
        volatile Instant finishedAt;

        Job(UUID id, UUID schoolId, GenerateTimetableRequest request, Instant startedAt, int timeLimitSeconds, int lessons,
            List<String> warnings) {
            this.id = id;
            this.schoolId = schoolId;
            this.request = request;
            this.startedAt = startedAt;
            this.timeLimitSeconds = timeLimitSeconds;
            this.lessons = lessons;
            this.warnings = warnings;
        }
    }

    private final Map<UUID, Job> jobs = new ConcurrentHashMap<>();
    private final TimetableProblemBuilder builder;
    private final TimetableVersionWriter writer;
    private final TimetableSolverPort solver;
    private final CoreApi core;
    private final Clock clock;
    private final int defaultTimeLimit;

    public GenerateTimetableUseCase(TimetableProblemBuilder builder, TimetableVersionWriter writer, TimetableSolverPort solver,
                                    CoreApi core, Clock clock,
                                    @Value("${app.timetable.solver-time-limit-seconds:60}") int defaultTimeLimit) {
        this.builder = builder;
        this.writer = writer;
        this.solver = solver;
        this.core = core;
        this.clock = clock;
        this.defaultTimeLimit = defaultTimeLimit;
    }

    public GenerationJobResponse start(GenerateTimetableRequest request) {
        UUID schoolId = TenantContext.requireSchoolId();
        CoreApi.AcademicYearSummary year = core.findAcademicYear(request.academicYearId())
                .orElseThrow(() -> new ResourceNotFoundException("Academic year", request.academicYearId()));
        if ("CLOSED".equals(year.status())) {
            throw new BusinessRuleViolationException("YEAR_CLOSED", "Academic year " + year.name() + " is closed.");
        }
        if (request.termId() != null && core.findTerm(request.termId()).filter(t -> t.academicYearId().equals(year.id())).isEmpty()) {
            throw new BusinessRuleViolationException("TERM_OTHER_YEAR", "The term does not belong to this academic year.");
        }
        boolean running = jobs.values().stream()
                .anyMatch(j -> j.schoolId.equals(schoolId) && (j.status == Status.SOLVING || j.status == Status.SAVING));
        if (running) {
            throw new BusinessRuleViolationException("GENERATION_RUNNING", "A timetable is already being generated for this school.");
        }
        TimetableProblemBuilder.Built built = builder.build(request.academicYearId(), request.termId());
        if (built.lessons().isEmpty()) {
            throw new BusinessRuleViolationException("NOTHING_TO_SCHEDULE",
                    "No lessons to schedule: add class subjects and assign their teachers first.");
        }
        int limit = request.timeLimitSeconds() == null ? defaultTimeLimit : request.timeLimitSeconds();
        UUID jobId = UUID.randomUUID();
        Job job = new Job(jobId, schoolId, request, clock.instant(), limit, built.lessons().size(), built.warnings());
        jobs.put(jobId, job);
        solver.solve(jobId, built.problem(), Duration.ofSeconds(limit),
                score -> job.bestScore = score,
                result -> finish(job, built, result),
                error -> fail(job, error));
        return respond(job);
    }

    public GenerationJobResponse status(UUID jobId) {
        return respond(requireJob(jobId));
    }

    public GenerationJobResponse stop(UUID jobId) {
        Job job = requireJob(jobId);
        if (job.status == Status.SOLVING) {
            solver.stop(jobId);
        }
        return respond(job);
    }

    private void finish(Job job, TimetableProblemBuilder.Built built, TimetableProblem.Result result) {
        job.status = Status.SAVING;
        job.bestScore = result.score();
        try {
            TimetableVersionWriter.Saved saved = TenantContext.callAsSchool(job.schoolId, () ->
                    writer.save(job.request.academicYearId(), job.request.termId(), job.request.name(), built, result));
            job.versionId = saved.versionId();
            job.unassigned = saved.unassignedLessons();
            job.status = Status.COMPLETED;
        } catch (RuntimeException e) {
            fail(job, e);
        } finally {
            job.finishedAt = clock.instant();
        }
    }

    private void fail(Job job, Throwable error) {
        log.error("Timetable generation {} failed", job.id, error);
        job.message = error.getMessage();
        job.status = Status.FAILED;
        job.finishedAt = clock.instant();
    }

    private Job requireJob(UUID jobId) {
        Job job = jobs.get(jobId);
        if (job == null || !job.schoolId.equals(TenantContext.requireSchoolId())) {
            throw new ResourceNotFoundException("Generation job", jobId);
        }
        return job;
    }

    private GenerationJobResponse respond(Job job) {
        Instant end = job.finishedAt == null ? clock.instant() : job.finishedAt;
        long elapsed = Math.max(0, Duration.between(job.startedAt, end).toSeconds());
        int progress = job.status == Status.COMPLETED || job.status == Status.FAILED ? 100
                : (int) Math.min(99, elapsed * 100 / Math.max(1, job.timeLimitSeconds));
        return new GenerationJobResponse(job.id, job.status.name(), job.request.name(), job.request.academicYearId(),
                job.request.termId(), job.startedAt, elapsed, job.timeLimitSeconds, progress, job.bestScore, job.lessons,
                job.unassigned, job.versionId, job.message, job.warnings);
    }
}
