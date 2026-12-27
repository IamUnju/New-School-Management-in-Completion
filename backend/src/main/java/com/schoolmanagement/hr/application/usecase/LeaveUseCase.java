package com.schoolmanagement.hr.application.usecase;

import com.schoolmanagement.hr.application.dto.request.HrRequests;
import com.schoolmanagement.hr.application.dto.response.HrResponses;
import com.schoolmanagement.hr.domain.model.Employee;
import com.schoolmanagement.hr.domain.model.LeaveRequest;
import com.schoolmanagement.hr.domain.model.LeaveStatus;
import com.schoolmanagement.hr.domain.model.LeaveType;
import com.schoolmanagement.hr.domain.repository.EmployeeRepository;
import com.schoolmanagement.hr.domain.repository.LeaveRequestRepository;
import com.schoolmanagement.hr.domain.repository.LeaveTypeRepository;
import com.schoolmanagement.hr.domain.service.WorkingDays;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.CurrentUser;
import com.schoolmanagement.shared.web.PageRequests;
import com.schoolmanagement.shared.web.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Leave types (with Tanzanian defaults) and leave requests. A request is counted in working days (Monday–Friday); it
 * may not exceed what is left of the yearly entitlement or overlap the employee's other leave. Someone other than the
 * employee approves or rejects it (HR_LEAVE_APPROVE). Approved unpaid leave reduces pay in the payroll.
 */
@Service
public class LeaveUseCase {

    public static final String APPROVE = "HR_LEAVE_APPROVE";
    public static final String MANAGE = "HR_EMPLOYEE_MANAGE";

    /** name, days per year, paid (Employment and Labour Relations Act minimums; schools may change them). */
    private record Default(String name, int days, boolean paid) {
    }

    private static final List<Default> DEFAULTS = List.of(
            new Default("Annual leave", 28, true),
            new Default("Sick leave", 63, true),
            new Default("Maternity leave", 84, true),
            new Default("Paternity leave", 3, true),
            new Default("Compassionate leave", 4, true),
            new Default("Unpaid leave", 30, false));

    private final LeaveTypeRepository types;
    private final LeaveRequestRepository requests;
    private final EmployeeRepository employees;
    private final Clock clock;

    public LeaveUseCase(LeaveTypeRepository types, LeaveRequestRepository requests, EmployeeRepository employees, Clock clock) {
        this.types = types;
        this.requests = requests;
        this.employees = employees;
        this.clock = clock;
    }

    // ---- types

    @Transactional(readOnly = true)
    public List<HrResponses.LeaveTypeResponse> types() {
        return types.findAllByOrderByNameAsc().stream().map(LeaveUseCase::toResponse).toList();
    }

    /** Creates the default leave types that do not exist yet (idempotent). */
    @Transactional
    public List<HrResponses.LeaveTypeResponse> createDefaults() {
        for (Default d : DEFAULTS) {
            if (!types.existsByNameIgnoreCase(d.name())) {
                types.save(new LeaveType(d.name(), d.days(), d.paid()));
            }
        }
        types.flush();
        return types();
    }

    @Transactional
    public HrResponses.LeaveTypeResponse createType(HrRequests.LeaveTypeRequest request) {
        if (types.existsByNameIgnoreCase(request.name().trim())) {
            throw new BusinessRuleViolationException("DUPLICATE_NAME", "A leave type with this name already exists.");
        }
        LeaveType type = new LeaveType(request.name(), request.annualDays(), request.paid());
        type.update(request.name(), request.annualDays(), request.paid(), request.active());
        return toResponse(types.save(type));
    }

    @Transactional
    public HrResponses.LeaveTypeResponse updateType(UUID id, HrRequests.LeaveTypeRequest request) {
        LeaveType type = types.findById(id).orElseThrow(() -> new ResourceNotFoundException("Leave type", id));
        type.update(request.name(), request.annualDays(), request.paid(), request.active());
        return toResponse(type);
    }

    // ---- requests

    @Transactional(readOnly = true)
    public PageResponse<HrResponses.LeaveRequestResponse> search(LeaveStatus status, UUID employeeId, Pageable pageable) {
        var page = requests.search(status, employeeId, PageRequests.of(pageable, Set.of("startDate", "requestedAt"),
                Sort.by(Sort.Direction.DESC, "startDate")));
        Map<UUID, Employee> people = people(page.getContent().stream().map(LeaveRequest::getEmployeeId).toList());
        UUID me = CurrentUser.findUserId().orElse(null);
        return PageResponse.from(page, r -> toResponse(r, people.get(r.getEmployeeId()), me));
    }

    /** HR records a request for any employee; anyone linked to an employee may request their own leave. */
    @Transactional
    public HrResponses.LeaveRequestResponse request(HrRequests.LeaveInput input) {
        Employee employee;
        boolean hr = CurrentUser.require().hasPermission(MANAGE) || CurrentUser.require().hasPermission(APPROVE);
        if (input.employeeId() == null) {
            employee = self();
        } else {
            employee = employees.findDetailed(input.employeeId())
                    .orElseThrow(() -> new ResourceNotFoundException("Employee", input.employeeId()));
            if (!hr && !CurrentUser.userId().equals(employee.getUserId())) {
                throw new AccessDeniedException("You can only request leave for yourself.");
            }
        }
        if (!employee.employed()) {
            throw new BusinessRuleViolationException("NOT_EMPLOYED", "Leave is only for current staff.");
        }
        LeaveType type = types.findById(input.leaveTypeId())
                .orElseThrow(() -> new ResourceNotFoundException("Leave type", input.leaveTypeId()));
        if (input.endDate().isBefore(input.startDate())) {
            throw new BusinessRuleViolationException("INVALID_DATES", "The leave must end on or after its first day.");
        }
        if (input.startDate().getYear() != input.endDate().getYear()) {
            throw new BusinessRuleViolationException("SPLIT_BY_YEAR", "Leave that crosses into a new year must be requested per year.");
        }
        int days = WorkingDays.between(input.startDate(), input.endDate());
        List<LeaveRequest> existing = requests.findOfEmployee(employee.getId());
        if (existing.stream().anyMatch(r -> r.counts() && !r.getEndDate().isBefore(input.startDate())
                && !r.getStartDate().isAfter(input.endDate()))) {
            throw new BusinessRuleViolationException("LEAVE_OVERLAP", "The dates overlap leave already requested.");
        }
        int used = existing.stream().filter(r -> r.counts() && r.getLeaveType().equals(type)
                && r.getStartDate().getYear() == input.startDate().getYear()).mapToInt(LeaveRequest::getDays).sum();
        if (used + days > type.getAnnualDays()) {
            throw new BusinessRuleViolationException("LEAVE_EXCEEDS_BALANCE", "Only " + Math.max(0, type.getAnnualDays() - used)
                    + " day(s) of " + type.getName() + " are left this year; this request needs " + days + ".");
        }
        LeaveRequest request = requests.save(new LeaveRequest(employee.getId(), type, input.startDate(), input.endDate(), days,
                input.reason(), CurrentUser.userId(), OffsetDateTime.now(clock)));
        return toResponse(request, employee, CurrentUser.userId());
    }

    @Transactional
    public HrResponses.LeaveRequestResponse approve(UUID id, String note) {
        LeaveRequest request = require(id);
        Employee employee = notOwn(request);
        request.approve(CurrentUser.userId(), note, OffsetDateTime.now(clock));
        return toResponse(request, employee, CurrentUser.userId());
    }

    @Transactional
    public HrResponses.LeaveRequestResponse reject(UUID id, String note) {
        LeaveRequest request = require(id);
        Employee employee = notOwn(request);
        request.reject(CurrentUser.userId(), note, OffsetDateTime.now(clock));
        return toResponse(request, employee, CurrentUser.userId());
    }

    /** The employee cancels their own request; HR may cancel anyone's. */
    @Transactional
    public HrResponses.LeaveRequestResponse cancel(UUID id) {
        LeaveRequest request = require(id);
        Employee employee = employees.findDetailed(request.getEmployeeId()).orElseThrow();
        boolean own = CurrentUser.userId().equals(employee.getUserId());
        boolean hr = CurrentUser.require().hasPermission(MANAGE) || CurrentUser.require().hasPermission(APPROVE);
        if (!own && !hr) {
            throw new AccessDeniedException("You can only cancel your own leave.");
        }
        request.cancel(LocalDate.now(clock));
        return toResponse(request, employee, CurrentUser.userId());
    }

    @Transactional(readOnly = true)
    public List<HrResponses.LeaveBalance> balances(UUID employeeId, int year) {
        employees.findDetailed(employeeId).orElseThrow(() -> new ResourceNotFoundException("Employee", employeeId));
        return balancesOf(employeeId, year);
    }

    /** The signed-in employee's balances and requests for a year. */
    @Transactional(readOnly = true)
    public HrResponses.MyLeave mine(int year) {
        Employee me = self();
        UUID user = CurrentUser.userId();
        List<HrResponses.LeaveRequestResponse> list = requests.findOfEmployee(me.getId()).stream()
                .filter(r -> r.getStartDate().getYear() == year).map(r -> toResponse(r, me, user)).toList();
        return new HrResponses.MyLeave(me.getId(), me.fullName(), year, balancesOf(me.getId(), year), list);
    }

    private List<HrResponses.LeaveBalance> balancesOf(UUID employeeId, int year) {
        List<LeaveRequest> ofYear = requests.findOfEmployee(employeeId).stream()
                .filter(r -> r.getStartDate().getYear() == year).toList();
        return types.findAllByOrderByNameAsc().stream().filter(LeaveType::isActive).map(t -> {
            int taken = ofYear.stream().filter(r -> r.getLeaveType().equals(t) && r.getStatus() == LeaveStatus.APPROVED)
                    .mapToInt(LeaveRequest::getDays).sum();
            int pending = ofYear.stream().filter(r -> r.getLeaveType().equals(t) && r.getStatus() == LeaveStatus.PENDING)
                    .mapToInt(LeaveRequest::getDays).sum();
            return new HrResponses.LeaveBalance(t.getId(), t.getName(), t.isPaid(), t.getAnnualDays(), taken, pending,
                    Math.max(0, t.getAnnualDays() - taken - pending));
        }).toList();
    }

    private Employee notOwn(LeaveRequest request) {
        Employee employee = employees.findDetailed(request.getEmployeeId()).orElseThrow();
        if (CurrentUser.userId().equals(employee.getUserId())) {
            throw new BusinessRuleViolationException("OWN_LEAVE", "Someone else must decide on your own leave request.");
        }
        return employee;
    }

    private Employee self() {
        return employees.findByUserId(CurrentUser.userId())
                .orElseThrow(() -> new BusinessRuleViolationException("NOT_AN_EMPLOYEE", "Your login is not linked to a staff record."));
    }

    private LeaveRequest require(UUID id) {
        return requests.findById(id).orElseThrow(() -> new ResourceNotFoundException("Leave request", id));
    }

    private Map<UUID, Employee> people(List<UUID> ids) {
        return ids.isEmpty() ? Map.of() : employees.findByIdIn(ids).stream().collect(Collectors.toMap(Employee::getId, Function.identity()));
    }

    private static HrResponses.LeaveTypeResponse toResponse(LeaveType t) {
        return new HrResponses.LeaveTypeResponse(t.getId(), t.getName(), t.getAnnualDays(), t.isPaid(), t.isActive());
    }

    private static HrResponses.LeaveRequestResponse toResponse(LeaveRequest r, Employee e, UUID currentUser) {
        return new HrResponses.LeaveRequestResponse(r.getId(), r.getEmployeeId(), e == null ? null : e.getEmployeeNumber(),
                e == null ? null : e.fullName(), r.getLeaveType().getId(), r.getLeaveType().getName(), r.getLeaveType().isPaid(),
                r.getStartDate(), r.getEndDate(), r.getDays(), r.getReason(), r.getStatus().name(), r.getRequestedAt(),
                r.getDecidedAt(), r.getDecisionNote(), e != null && currentUser != null && currentUser.equals(e.getUserId()));
    }
}
