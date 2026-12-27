package com.schoolmanagement.timetable.application.usecase;

import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.timetable.application.dto.request.RoomAvailabilityRequest;
import com.schoolmanagement.timetable.application.dto.response.RoomAvailabilityResponse;
import com.schoolmanagement.timetable.domain.model.Period;
import com.schoolmanagement.timetable.domain.model.RoomAvailability;
import com.schoolmanagement.timetable.domain.repository.PeriodRepository;
import com.schoolmanagement.timetable.domain.repository.RoomAvailabilityRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Times a classroom cannot be used; the solver and manual edits respect them. */
@Service
public class RoomAvailabilityUseCase {

    private final RoomAvailabilityRepository availability;
    private final PeriodRepository periods;
    private final CoreApi core;

    public RoomAvailabilityUseCase(RoomAvailabilityRepository availability, PeriodRepository periods, CoreApi core) {
        this.availability = availability;
        this.periods = periods;
        this.core = core;
    }

    @Transactional(readOnly = true)
    public RoomAvailabilityResponse get(UUID classroomId) {
        requireRoom(classroomId);
        return new RoomAvailabilityResponse(classroomId, availability.findForSchool(TenantContext.requireSchoolId(), classroomId)
                .stream().filter(a -> !a.isAvailable())
                .map(a -> new RoomAvailabilityResponse.Slot(a.getDayOfWeek(), a.getPeriod().getId())).toList());
    }

    @Transactional
    public RoomAvailabilityResponse replace(UUID classroomId, RoomAvailabilityRequest request) {
        requireRoom(classroomId);
        availability.deleteAll(availability.findForSchool(TenantContext.requireSchoolId(), classroomId));
        availability.flush();
        Set<String> seen = new HashSet<>();
        for (RoomAvailabilityRequest.Slot slot : request.unavailable()) {
            if (!seen.add(slot.dayOfWeek() + ":" + slot.periodId())) {
                continue;
            }
            Period period = periods.findById(slot.periodId())
                    .orElseThrow(() -> new ResourceNotFoundException("Period", slot.periodId()));
            availability.save(new RoomAvailability(classroomId, slot.dayOfWeek(), period, false));
        }
        availability.flush();
        return get(classroomId);
    }

    private void requireRoom(UUID classroomId) {
        List<CoreApi.ClassroomSummary> rooms = core.classrooms();
        if (rooms.stream().noneMatch(r -> r.id().equals(classroomId))) {
            throw new ResourceNotFoundException("Classroom", classroomId);
        }
    }
}
