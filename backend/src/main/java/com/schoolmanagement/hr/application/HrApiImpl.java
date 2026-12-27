package com.schoolmanagement.hr.application;

import com.schoolmanagement.hr.HrApi;
import com.schoolmanagement.hr.application.mapper.HrMapper;
import com.schoolmanagement.hr.domain.repository.EmployeeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
class HrApiImpl implements HrApi {

    private final EmployeeRepository employees;
    private final HrMapper mapper;
    private final com.schoolmanagement.hr.domain.repository.LeaveRequestRepository leave;

    HrApiImpl(EmployeeRepository employees, HrMapper mapper,
              com.schoolmanagement.hr.domain.repository.LeaveRequestRepository leave) {
        this.employees = employees;
        this.mapper = mapper;
        this.leave = leave;
    }

    @Override
    public List<PayrollEmployee> payrollEmployees() {
        return employees.findEmployed().stream().map(e -> new PayrollEmployee(e.getId(), e.getEmployeeNumber(), e.fullName(),
                e.getPhone(), e.getDepartment() == null ? null : e.getDepartment().getName(), e.getBankName(),
                e.getBankAccountNumber(), e.getTinNumber(), e.getNssfNumber(), e.getEmploymentDate(), e.getStatus().name(),
                e.getUserId())).toList();
    }

    @Override
    public java.util.Map<UUID, Integer> unpaidLeaveDays(java.time.LocalDate from, java.time.LocalDate to) {
        java.util.Map<UUID, Integer> days = new java.util.HashMap<>();
        leave.findOverlapping(from, to).stream()
                .filter(r -> r.getStatus() == com.schoolmanagement.hr.domain.model.LeaveStatus.APPROVED && !r.getLeaveType().isPaid())
                .forEach(r -> days.merge(r.getEmployeeId(),
                        com.schoolmanagement.hr.domain.service.WorkingDays.overlap(r.getStartDate(), r.getEndDate(), from, to),
                        Integer::sum));
        days.values().removeIf(v -> v == 0);
        return days;
    }

    @Override
    public Optional<EmployeeSummary> findEmployee(UUID employeeId) {
        return employees.findDetailed(employeeId).map(mapper::toSummary);
    }

    @Override
    public List<EmployeeSummary> findEmployees(Collection<UUID> employeeIds) {
        return employeeIds.isEmpty() ? List.of() : employees.findByIdIn(employeeIds).stream().map(mapper::toSummary).toList();
    }

    @Override
    public List<EmployeeSummary> teachers() {
        return employees.findTeachers().stream().map(mapper::toSummary).toList();
    }

    @Override
    public Optional<EmployeeSummary> findByUserId(UUID userId) {
        return employees.findByUserId(userId).map(mapper::toSummary);
    }
}
