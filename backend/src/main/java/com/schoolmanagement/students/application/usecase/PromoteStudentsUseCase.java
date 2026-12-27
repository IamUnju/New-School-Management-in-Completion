package com.schoolmanagement.students.application.usecase;

import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.students.application.dto.request.PromotionRequest;
import com.schoolmanagement.students.application.dto.response.PromotionPreviewResponse;
import com.schoolmanagement.students.application.dto.response.PromotionResultResponse;
import com.schoolmanagement.students.application.port.SchoolStructurePort;
import com.schoolmanagement.students.domain.model.EnrollmentStatus;
import com.schoolmanagement.students.domain.model.Student;
import com.schoolmanagement.students.domain.model.StudentEnrollment;
import com.schoolmanagement.students.domain.model.StudentStatus;
import com.schoolmanagement.students.domain.repository.StudentEnrollmentRepository;
import com.schoolmanagement.students.domain.service.ClassPlacement;
import com.schoolmanagement.students.domain.service.PromotionPolicy;
import com.schoolmanagement.students.events.StudentEnrolledEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Year-end promotion, preview → confirm. Each ACTIVE enrollment of the old year is closed as PROMOTED,
 * REPEATED, GRADUATED or WITHDRAWN; promoted students and repeaters get a new enrollment in the next year
 * (next grade level by sequence number, same stream where possible). History is never overwritten, and a
 * student already enrolled in the next year is skipped, so the run can be repeated safely.
 */
@Service
public class PromoteStudentsUseCase {

    private final StudentEnrollmentRepository enrollments;
    private final SchoolStructurePort structure;
    private final StudentAccess access;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public PromoteStudentsUseCase(StudentEnrollmentRepository enrollments, SchoolStructurePort structure,
                                  StudentAccess access, ApplicationEventPublisher events, Clock clock) {
        this.enrollments = enrollments;
        this.structure = structure;
        this.access = access;
        this.events = events;
        this.clock = clock;
    }

    /** Everything a run needs, loaded once. */
    private final class Plan {
        final SchoolStructurePort.YearInfo from;
        final SchoolStructurePort.YearInfo to;
        final PromotionPolicy policy;
        final Map<UUID, SchoolStructurePort.GradeInfo> grades;
        final Map<UUID, SchoolStructurePort.ClassInfo> fromClasses;
        final List<SchoolStructurePort.ClassInfo> toClasses;
        final Map<UUID, Long> toCounts;
        final List<StudentEnrollment> candidates;
        final Set<UUID> alreadyEnrolled;

        Plan(PromotionRequest request) {
            if (request.fromAcademicYearId().equals(request.toAcademicYearId())) {
                throw new BusinessRuleViolationException("PROMOTION_SAME_YEAR", "Choose a different year to promote into.");
            }
            from = structure.findYear(request.fromAcademicYearId())
                    .orElseThrow(() -> new ResourceNotFoundException("Academic year", request.fromAcademicYearId()));
            to = structure.findYear(request.toAcademicYearId())
                    .orElseThrow(() -> new ResourceNotFoundException("Academic year", request.toAcademicYearId()));
            if (!to.startDate().isAfter(from.startDate())) {
                throw new BusinessRuleViolationException("PROMOTION_YEAR_ORDER", to.name() + " does not come after " + from.name() + ".");
            }
            if (to.closed()) {
                throw new BusinessRuleViolationException("YEAR_CLOSED", "Academic year " + to.name() + " is closed.");
            }
            List<SchoolStructurePort.GradeInfo> ordered = structure.gradesInOrder();
            policy = new PromotionPolicy(ordered.stream()
                    .map(g -> new PromotionPolicy.Grade(g.id(), g.sequenceNumber())).toList());
            grades = ordered.stream().collect(Collectors.toMap(SchoolStructurePort.GradeInfo::id, Function.identity()));
            fromClasses = structure.classesOfYear(from.id()).stream()
                    .collect(Collectors.toMap(SchoolStructurePort.ClassInfo::id, Function.identity()));
            toClasses = structure.classesOfYear(to.id()).stream().filter(SchoolStructurePort.ClassInfo::active).toList();
            toCounts = new HashMap<>();
            for (Object[] row : enrollments.countActiveByClass(access.schoolId(), to.id())) {
                toCounts.put((UUID) row[0], (Long) row[1]);
            }
            candidates = enrollments.findByYearAndStatus(access.schoolId(), from.id(), EnrollmentStatus.ACTIVE).stream()
                    .filter(e -> request.gradeLevelId() == null
                            || Optional.ofNullable(fromClasses.get(e.getClassId()))
                            .map(c -> c.gradeLevelId().equals(request.gradeLevelId())).orElse(false))
                    .toList();
            List<UUID> ids = candidates.stream().map(e -> e.getStudent().getId()).toList();
            alreadyEnrolled = ids.isEmpty() ? Set.of() : enrollments.findForStudents(access.schoolId(), ids, to.id()).stream()
                    .map(e -> e.getStudent().getId()).collect(Collectors.toSet());
        }

        Optional<SchoolStructurePort.ClassInfo> place(UUID targetGrade, UUID currentStreamId) {
            List<ClassPlacement.Candidate> options = toClasses.stream().map(c -> new ClassPlacement.Candidate(c.id(),
                    c.gradeLevelId(), c.streamId(), c.name(), toCounts.getOrDefault(c.id(), 0L))).toList();
            return ClassPlacement.place(targetGrade, currentStreamId, options)
                    .map(candidate -> toClasses.stream().filter(c -> c.id().equals(candidate.classId())).findFirst().orElseThrow());
        }

        void count(UUID classId) {
            toCounts.merge(classId, 1L, Long::sum);
        }
    }

    @Transactional(readOnly = true)
    public PromotionPreviewResponse preview(PromotionRequest request) {
        Plan plan = new Plan(request);
        Map<UUID, PromotionRequest.Decision> chosen = decisionsByStudent(request);
        List<PromotionPreviewResponse.Row> rows = new ArrayList<>();
        for (StudentEnrollment e : plan.candidates) {
            Student s = e.getStudent();
            SchoolStructurePort.ClassInfo current = plan.fromClasses.get(e.getClassId());
            if (current == null) {
                continue;
            }
            UUID grade = current.gradeLevelId();
            PromotionPolicy.Decision decision = Optional.ofNullable(chosen.get(s.getId()))
                    .map(PromotionRequest.Decision::decision).orElse(plan.policy.defaultDecision(grade));
            String problem = null;
            SchoolStructurePort.ClassInfo target = null;
            if (plan.alreadyEnrolled.contains(s.getId())) {
                problem = "ALREADY_ENROLLED";
            } else if (decision == PromotionPolicy.Decision.PROMOTE && plan.policy.isFinalGrade(grade)) {
                problem = "FINAL_GRADE";
            } else {
                Optional<UUID> targetGrade = plan.policy.targetGrade(grade, decision);
                if (targetGrade.isPresent()) {
                    target = plan.place(targetGrade.get(), current.streamId()).orElse(null);
                    if (target == null) {
                        problem = "NO_TARGET_CLASS";
                    } else {
                        plan.count(target.id());
                    }
                }
            }
            SchoolStructurePort.GradeInfo gradeInfo = plan.grades.get(grade);
            rows.add(new PromotionPreviewResponse.Row(s.getId(), s.getAdmissionNumber(), s.fullName(), current.id(),
                    current.name(), grade, gradeInfo == null ? null : gradeInfo.name(), plan.policy.isFinalGrade(grade),
                    decision.name(), target == null ? null : target.id(), target == null ? null : target.name(), problem));
        }
        rows.sort((a, b) -> {
            int bySequence = Integer.compare(sequence(plan, a.gradeLevelId()), sequence(plan, b.gradeLevelId()));
            if (bySequence != 0) {
                return bySequence;
            }
            int byClass = a.currentClassName().compareTo(b.currentClassName());
            return byClass != 0 ? byClass : a.fullName().compareTo(b.fullName());
        });
        return new PromotionPreviewResponse(plan.from.id(), plan.from.name(), plan.to.id(), plan.to.name(), rows,
                plan.toClasses.stream().map(c -> new PromotionPreviewResponse.TargetClass(c.id(), c.name(), c.gradeLevelId()))
                        .toList());
    }

    @Transactional
    public PromotionResultResponse confirm(PromotionRequest request) {
        Plan plan = new Plan(request);
        Map<UUID, PromotionRequest.Decision> chosen = decisionsByStudent(request);
        Map<UUID, SchoolStructurePort.ClassInfo> toById = plan.toClasses.stream()
                .collect(Collectors.toMap(SchoolStructurePort.ClassInfo::id, Function.identity()));
        int promoted = 0;
        int repeated = 0;
        int graduated = 0;
        int withdrawn = 0;
        List<PromotionResultResponse.Skipped> skipped = new ArrayList<>();
        for (StudentEnrollment e : plan.candidates) {
            Student s = e.getStudent();
            SchoolStructurePort.ClassInfo current = plan.fromClasses.get(e.getClassId());
            if (current == null) {
                continue;
            }
            if (plan.alreadyEnrolled.contains(s.getId())) {
                skipped.add(new PromotionResultResponse.Skipped(s.getId(), s.fullName(), "ALREADY_ENROLLED"));
                continue;
            }
            UUID grade = current.gradeLevelId();
            PromotionRequest.Decision explicit = chosen.get(s.getId());
            PromotionPolicy.Decision decision = explicit == null ? plan.policy.defaultDecision(grade) : explicit.decision();
            if (decision == PromotionPolicy.Decision.PROMOTE && plan.policy.isFinalGrade(grade)) {
                skipped.add(new PromotionResultResponse.Skipped(s.getId(), s.fullName(), "FINAL_GRADE"));
                continue;
            }
            Optional<UUID> targetGrade = plan.policy.targetGrade(grade, decision);
            SchoolStructurePort.ClassInfo target = null;
            if (targetGrade.isPresent()) {
                if (explicit != null && explicit.targetClassId() != null) {
                    target = toById.get(explicit.targetClassId());
                    if (target == null || !target.gradeLevelId().equals(targetGrade.get())) {
                        skipped.add(new PromotionResultResponse.Skipped(s.getId(), s.fullName(), "TARGET_CLASS_GRADE"));
                        continue;
                    }
                } else {
                    target = plan.place(targetGrade.get(), current.streamId()).orElse(null);
                }
                if (target == null) {
                    skipped.add(new PromotionResultResponse.Skipped(s.getId(), s.fullName(), "NO_TARGET_CLASS"));
                    continue;
                }
                plan.count(target.id());
            }
            switch (decision) {
                case PROMOTE -> {
                    e.close(EnrollmentStatus.PROMOTED);
                    promoted++;
                }
                case REPEAT -> {
                    e.close(EnrollmentStatus.REPEATED);
                    repeated++;
                }
                case GRADUATE -> {
                    e.close(EnrollmentStatus.GRADUATED);
                    s.changeStatus(StudentStatus.GRADUATED);
                    graduated++;
                }
                case WITHDRAW -> {
                    e.close(EnrollmentStatus.WITHDRAWN);
                    s.changeStatus(StudentStatus.DROPPED);
                    withdrawn++;
                }
            }
            if (target != null) {
                StudentEnrollment next = enrollments.save(new StudentEnrollment(s, plan.to.id(), target.id(), e.isBoarder(),
                        plan.to.startDate()));
                events.publishEvent(new StudentEnrolledEvent(access.schoolId(), s.getId(), next.getId(), plan.to.id(),
                        target.id(), next.isBoarder(), clock.instant()));
            }
        }
        return new PromotionResultResponse(promoted, repeated, graduated, withdrawn, skipped.size(), skipped);
    }

    private static Map<UUID, PromotionRequest.Decision> decisionsByStudent(PromotionRequest request) {
        if (request.decisions() == null) {
            return Map.of();
        }
        Map<UUID, PromotionRequest.Decision> map = new HashMap<>();
        for (PromotionRequest.Decision d : request.decisions()) {
            if (map.put(d.studentId(), d) != null) {
                throw new BusinessRuleViolationException("PROMOTION_DUPLICATE", "A student has two decisions.");
            }
        }
        return map;
    }

    private static int sequence(Plan plan, UUID gradeLevelId) {
        SchoolStructurePort.GradeInfo grade = plan.grades.get(gradeLevelId);
        return grade == null ? Integer.MAX_VALUE : grade.sequenceNumber();
    }
}
