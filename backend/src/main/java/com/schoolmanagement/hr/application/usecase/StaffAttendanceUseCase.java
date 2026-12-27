package com.schoolmanagement.hr.application.usecase;

import com.schoolmanagement.hr.application.dto.request.HrRequests;
import com.schoolmanagement.hr.application.dto.response.HrResponses;
import com.schoolmanagement.hr.domain.model.Employee;
import com.schoolmanagement.hr.domain.model.LeaveRequest;
import com.schoolmanagement.hr.domain.model.LeaveStatus;
import com.schoolmanagement.hr.domain.model.StaffAttendance;
import com.schoolmanagement.hr.domain.model.StaffAttendanceStatus;
import com.schoolmanagement.hr.domain.repository.EmployeeRepository;
import com.schoolmanagement.hr.domain.repository.LeaveRequestRepository;
import com.schoolmanagement.hr.domain.repository.StaffAttendanceRepository;
import com.schoolmanagement.hr.domain.service.WorkingDays;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Daily staff attendance register and a summary per employee for a date range. */
@Service
public class StaffAttendanceUseCase {

    private final EmployeeRepository employees;
    private final StaffAttendanceRepository attendance;
    private final LeaveRequestRepository leave;
    private final Clock clock;

    public StaffAttendanceUseCase(EmployeeRepository employees, StaffAttendanceRepository attendance,
                                  LeaveRequestRepository leave, Clock clock) {
        this.employees = employees;
        this.attendance = attendance;
        this.leave = leave;
        this.clock = clock;
    }

    /** Every employed person for the day; people on approved leave are shown as ON_LEAVE until recorded otherwise. */
    @Transactional(readOnly = true)
    public HrResponses.AttendanceRegister register(LocalDate date) {
        Map<UUID, StaffAttendance> recorded = attendance.findByDate(date).stream()
                .collect(Collectors.toMap(StaffAttendance::getEmployeeId, Function.identity()));
        Set<UUID> onLeave = onLeave(date, date).keySet();
        List<HrResponses.AttendanceRow> rows = new ArrayList<>();
        for (Employee e : employees.findEmployed()) {
            StaffAttendance a = recorded.get(e.getId());
            boolean leaveToday = onLeave.contains(e.getId());
            rows.add(new HrResponses.AttendanceRow(e.getId(), e.getEmployeeNumber(), e.fullName(),
                    e.getDepartment() == null ? null : e.getDepartment().getName(),
                    a != null ? a.getStatus().name() : leaveToday ? StaffAttendanceStatus.ON_LEAVE.name() : null,
                    a == null ? null : a.getCheckIn(), a == null ? null : a.getCheckOut(), a == null ? null : a.getRemarks(),
                    leaveToday, a != null));
        }
        Map<String, Long> counts = new TreeMap<>(rows.stream().filter(r -> r.status() != null)
                .collect(Collectors.groupingBy(HrResponses.AttendanceRow::status, Collectors.counting())));
        return new HrResponses.AttendanceRegister(date, WorkingDays.isWorkingDay(date), rows, counts);
    }

    @Transactional
    public HrResponses.AttendanceRegister save(HrRequests.AttendanceRequest request) {
        if (request.date().isAfter(LocalDate.now(clock))) {
            throw new BusinessRuleViolationException("FUTURE_DATE", "Attendance cannot be recorded for a future day.");
        }
        Set<UUID> employed = employees.findEmployed().stream().map(Employee::getId).collect(Collectors.toSet());
        Map<UUID, StaffAttendance> recorded = attendance.findByDate(request.date()).stream()
                .collect(Collectors.toMap(StaffAttendance::getEmployeeId, Function.identity()));
        Set<UUID> seen = new HashSet<>();
        UUID by = CurrentUser.userId();
        List<StaffAttendance> changed = new ArrayList<>();
        for (HrRequests.AttendanceEntry entry : request.entries()) {
            if (!seen.add(entry.employeeId())) {
                throw new BusinessRuleViolationException("DUPLICATE_EMPLOYEE", "An employee appears twice in the register.");
            }
            if (!employed.contains(entry.employeeId())) {
                throw new BusinessRuleViolationException("NOT_EMPLOYED", "Attendance is recorded only for current staff.");
            }
            StaffAttendance row = recorded.getOrDefault(entry.employeeId(), new StaffAttendance(entry.employeeId(), request.date()));
            row.mark(entry.status(), entry.checkIn(), entry.checkOut(), entry.remarks(), by);
            changed.add(row);
        }
        attendance.saveAll(changed);
        attendance.flush();
        return register(request.date());
    }

    @Transactional(readOnly = true)
    public HrResponses.AttendanceSummary summary(LocalDate from, LocalDate to) {
        if (to.isBefore(from) || from.plusDays(366).isBefore(to)) {
            throw new BusinessRuleViolationException("INVALID_RANGE", "Choose a range of at most one year.");
        }
        Map<UUID, List<StaffAttendance>> byEmployee = attendance.findBetween(from, to).stream()
                .collect(Collectors.groupingBy(StaffAttendance::getEmployeeId));
        int workingDays = WorkingDays.between(from, to);
        List<HrResponses.AttendanceSummaryRow> rows = new ArrayList<>();
        for (Employee e : employees.findEmployed()) {
            Map<StaffAttendanceStatus, Long> counts = byEmployee.getOrDefault(e.getId(), List.of()).stream()
                    .collect(Collectors.groupingBy(StaffAttendance::getStatus, Collectors.counting()));
            int present = counts.getOrDefault(StaffAttendanceStatus.PRESENT, 0L).intValue();
            int late = counts.getOrDefault(StaffAttendanceStatus.LATE, 0L).intValue();
            int absent = counts.getOrDefault(StaffAttendanceStatus.ABSENT, 0L).intValue();
            int away = counts.getOrDefault(StaffAttendanceStatus.ON_LEAVE, 0L).intValue();
            rows.add(new HrResponses.AttendanceSummaryRow(e.getId(), e.getEmployeeNumber(), e.fullName(), present, late,
                    absent, away, Math.max(0, workingDays - present - late - absent - away)));
        }
        return new HrResponses.AttendanceSummary(from, to, workingDays, rows);
    }

    /** Employees with approved leave on some day of [from, to]. */
    private Map<UUID, List<LeaveRequest>> onLeave(LocalDate from, LocalDate to) {
        Map<UUID, List<LeaveRequest>> map = new HashMap<>();
        leave.findOverlapping(from, to).stream().filter(r -> r.getStatus() == LeaveStatus.APPROVED)
                .forEach(r -> map.computeIfAbsent(r.getEmployeeId(), k -> new ArrayList<>()).add(r));
        return map;
    }
}
