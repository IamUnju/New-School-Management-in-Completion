package com.schoolmanagement.timetable.application.usecase;

import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.timetable.application.dto.request.PeriodRequest;
import com.schoolmanagement.timetable.application.dto.response.PeriodResponse;
import com.schoolmanagement.timetable.domain.model.Period;
import com.schoolmanagement.timetable.domain.repository.PeriodRepository;
import com.schoolmanagement.timetable.domain.repository.TimetableEntryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** The periods of the school day (school-wide, or per education level). */
@Service
public class ManagePeriodsUseCase {

    private final PeriodRepository periods;
    private final TimetableEntryRepository entries;
    private final CoreApi core;

    public ManagePeriodsUseCase(PeriodRepository periods, TimetableEntryRepository entries, CoreApi core) {
        this.periods = periods;
        this.entries = entries;
        this.core = core;
    }

    @Transactional(readOnly = true)
    public List<PeriodResponse> list() {
        return periods.findAllOrdered().stream().map(ManagePeriodsUseCase::respond).toList();
    }

    @Transactional
    public PeriodResponse create(PeriodRequest request) {
        if (request.levelId() != null && core.gradeLevelsInOrder().stream().noneMatch(g -> g.levelId().equals(request.levelId()))) {
            throw new ResourceNotFoundException("Education level", request.levelId());
        }
        Period period = new Period(request.levelId(), request.name(), request.sequenceNumber(), request.startTime(),
                request.endTime(), request.breakPeriod());
        checkPlan(period);
        return respond(periods.save(period));
    }

    @Transactional
    public PeriodResponse update(UUID id, PeriodRequest request) {
        Period period = require(id);
        period.update(request.name(), request.sequenceNumber(), request.startTime(), request.endTime(), request.breakPeriod());
        checkPlan(period);
        return respond(period);
    }

    @Transactional
    public void delete(UUID id) {
        Period period = require(id);
        if (entries.usesPeriod(id)) {
            throw new BusinessRuleViolationException("PERIOD_IN_USE", "Timetables use this period; delete them first.");
        }
        periods.delete(period);
    }

    /**
     * Creates the standard day when the school has no periods yet: 8 periods of 40 minutes from 07:30 with a tea
     * break and lunch; pre-primary classes get a shorter morning of 5 periods of 30 minutes.
     */
    @Transactional
    public List<PeriodResponse> createDefaults() {
        if (!periods.findAllOrdered().isEmpty()) {
            throw new BusinessRuleViolationException("PERIODS_EXIST", "The school already has periods.");
        }
        LocalTime time = LocalTime.of(7, 30);
        int sequence = 1;
        int lesson = 1;
        for (int i = 1; i <= 8; i++) {
            time = add(null, "Period " + lesson++, sequence++, time, 40, false);
            if (i == 3) {
                time = add(null, "Tea break", sequence++, time, 20, true);
            } else if (i == 6) {
                time = add(null, "Lunch", sequence++, time, 40, true);
            }
        }
        core.gradeLevelsInOrder().stream().filter(g -> "PRE_PRIMARY".equals(g.levelCode())).findFirst().ifPresent(g -> {
            LocalTime t = LocalTime.of(8, 0);
            int s = 1;
            for (int i = 1; i <= 5; i++) {
                t = add(g.levelId(), "Session " + i, s++, t, 30, false);
                if (i == 3) {
                    t = add(g.levelId(), "Play and snack", s++, t, 30, true);
                }
            }
        });
        return list();
    }

    private LocalTime add(UUID levelId, String name, int sequence, LocalTime start, int minutes, boolean isBreak) {
        LocalTime end = start.plusMinutes(minutes);
        periods.save(new Period(levelId, name, sequence, start, end, isBreak));
        return end;
    }

    /** Periods of one day plan must not share an order number or overlap in time. */
    private void checkPlan(Period candidate) {
        for (Period other : periods.findAllOrdered()) {
            if (other.getId().equals(candidate.getId()) || !Objects.equals(other.getLevelId(), candidate.getLevelId())) {
                continue;
            }
            if (other.getSequenceNumber() == candidate.getSequenceNumber()) {
                throw new BusinessRuleViolationException("PERIOD_SEQUENCE_TAKEN", "Another period already has number "
                        + candidate.getSequenceNumber() + ".");
            }
            if (other.overlaps(candidate)) {
                throw new BusinessRuleViolationException("PERIOD_OVERLAP", "The period overlaps " + other.getName() + ".");
            }
        }
    }

    Period require(UUID id) {
        return periods.findById(id).orElseThrow(() -> new ResourceNotFoundException("Period", id));
    }

    static PeriodResponse respond(Period p) {
        return new PeriodResponse(p.getId(), p.getLevelId(), p.getName(), p.getSequenceNumber(), p.getStartTime(),
                p.getEndTime(), p.isBreakPeriod());
    }
}
