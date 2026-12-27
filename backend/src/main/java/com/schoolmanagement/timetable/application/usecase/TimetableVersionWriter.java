package com.schoolmanagement.timetable.application.usecase;

import com.schoolmanagement.timetable.application.port.TimetableProblem;
import com.schoolmanagement.timetable.domain.model.Period;
import com.schoolmanagement.timetable.domain.model.TimetableEntry;
import com.schoolmanagement.timetable.domain.model.TimetableVersion;
import com.schoolmanagement.timetable.domain.repository.PeriodRepository;
import com.schoolmanagement.timetable.domain.repository.TimetableEntryRepository;
import com.schoolmanagement.timetable.domain.repository.TimetableVersionRepository;
import com.schoolmanagement.timetable.domain.service.ClashDetector;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Saves a solver result as a DRAFT version. Every placement is checked again with the clash rules (which the
 * database also enforces), so a result that is not fully feasible is saved without its clashing lessons;
 * those count as unassigned.
 */
@Component
public class TimetableVersionWriter {

    private final TimetableVersionRepository versions;
    private final TimetableEntryRepository entries;
    private final PeriodRepository periods;
    private final Clock clock;

    public TimetableVersionWriter(TimetableVersionRepository versions, TimetableEntryRepository entries,
                                  PeriodRepository periods, Clock clock) {
        this.versions = versions;
        this.entries = entries;
        this.periods = periods;
        this.clock = clock;
    }

    public record Saved(UUID versionId, int unassignedLessons) {
    }

    @Transactional
    public Saved save(UUID academicYearId, UUID termId, String name, TimetableProblemBuilder.Built built,
                      TimetableProblem.Result result) {
        Map<UUID, Period> periodById = periods.findAll().stream().collect(Collectors.toMap(Period::getId, Function.identity()));
        TimetableVersion version = versions.save(new TimetableVersion(academicYearId, termId, name, OffsetDateTime.now(clock)));
        List<ClashDetector.Occupancy> placed = new ArrayList<>();
        int saved = 0;
        for (TimetableProblem.Placement placement : result.placements()) {
            TimetableProblem.LessonSpec lesson = built.lessons().get(placement.lessonId());
            Period first = periodById.get(placement.periodId());
            Period second = placement.nextPeriodId() == null ? null : periodById.get(placement.nextPeriodId());
            if (lesson == null || first == null || (lesson.length() == 2 && second == null)) {
                continue;
            }
            List<Period> used = second == null ? List.of(first) : List.of(first, second);
            List<ClashDetector.Occupancy> candidate = used.stream().map(p -> new ClashDetector.Occupancy(null, lesson.classId(),
                    lesson.teacherId(), placement.roomId(), placement.dayOfWeek(), p.getStartTime(), p.getEndTime())).toList();
            if (candidate.stream().anyMatch(c -> !ClashDetector.clashes(c, placed).isEmpty())) {
                continue;
            }
            placed.addAll(candidate);
            for (Period p : used) {
                entries.save(new TimetableEntry(version, lesson.classId(), lesson.subjectId(), lesson.teacherId(),
                        placement.roomId(), p, placement.dayOfWeek()));
            }
            saved++;
        }
        int unassigned = built.lessons().size() - saved;
        version.recordSolverResult(result.score(), unassigned);
        return new Saved(version.getId(), unassigned);
    }
}
