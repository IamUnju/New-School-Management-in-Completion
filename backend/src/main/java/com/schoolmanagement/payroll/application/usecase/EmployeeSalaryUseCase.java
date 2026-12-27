package com.schoolmanagement.payroll.application.usecase;

import com.schoolmanagement.hr.HrApi;
import com.schoolmanagement.payroll.application.dto.request.PayrollRequests;
import com.schoolmanagement.payroll.application.dto.response.PayrollResponses;
import com.schoolmanagement.payroll.domain.model.EmployeeComponent;
import com.schoolmanagement.payroll.domain.model.SalaryAssignment;
import com.schoolmanagement.payroll.domain.model.SalaryComponent;
import com.schoolmanagement.payroll.domain.model.SalaryStructure;
import com.schoolmanagement.payroll.domain.repository.EmployeeComponentRepository;
import com.schoolmanagement.payroll.domain.repository.SalaryAssignmentRepository;
import com.schoolmanagement.payroll.domain.repository.SalaryComponentRepository;
import com.schoolmanagement.payroll.domain.repository.SalaryStructureRepository;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Each employee's basic salary and structure (dated), and their own components (HESLB, loans, allowances). */
@Service
public class EmployeeSalaryUseCase {

    private final HrApi hr;
    private final SalaryAssignmentRepository assignments;
    private final EmployeeComponentRepository employeeComponents;
    private final SalaryStructureRepository structures;
    private final SalaryComponentRepository components;
    private final Clock clock;

    public EmployeeSalaryUseCase(HrApi hr, SalaryAssignmentRepository assignments, EmployeeComponentRepository employeeComponents,
                                 SalaryStructureRepository structures, SalaryComponentRepository components, Clock clock) {
        this.hr = hr;
        this.assignments = assignments;
        this.employeeComponents = employeeComponents;
        this.structures = structures;
        this.components = components;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<PayrollResponses.EmployeeSalary> list() {
        LocalDate today = LocalDate.now(clock);
        Map<UUID, List<SalaryAssignment>> byEmployee = assignments.findAllWithStructure().stream()
                .collect(Collectors.groupingBy(SalaryAssignment::getEmployeeId));
        Map<UUID, Long> extras = employeeComponents.findAllWithComponent().stream().filter(c -> c.validOn(today))
                .collect(Collectors.groupingBy(EmployeeComponent::getEmployeeId, Collectors.counting()));
        return hr.payrollEmployees().stream().map(e -> summary(e, byEmployee.getOrDefault(e.id(), List.of()),
                extras.getOrDefault(e.id(), 0L).intValue(), today)).toList();
    }

    @Transactional(readOnly = true)
    public PayrollResponses.EmployeePayroll get(UUID employeeId) {
        HrApi.PayrollEmployee employee = employee(employeeId);
        LocalDate today = LocalDate.now(clock);
        List<SalaryAssignment> ofEmployee = assignments.findOfEmployee(employeeId);
        List<EmployeeComponent> own = employeeComponents.findOfEmployee(employeeId);
        return new PayrollResponses.EmployeePayroll(
                summary(employee, ofEmployee, (int) own.stream().filter(c -> c.validOn(today)).count(), today),
                ofEmployee.stream().map(EmployeeSalaryUseCase::toResponse).toList(),
                own.stream().map(c -> toResponse(c, today)).toList());
    }

    /** A new basic salary / structure from a date; the current assignment ends the day before. */
    @Transactional
    public PayrollResponses.EmployeePayroll assign(UUID employeeId, PayrollRequests.AssignmentRequest request) {
        employee(employeeId);
        SalaryStructure structure = structures.findById(request.structureId())
                .orElseThrow(() -> new ResourceNotFoundException("Structure", request.structureId()));
        for (SalaryAssignment existing : assignments.findOfEmployee(employeeId)) {
            if (existing.getEffectiveTo() == null || !existing.getEffectiveTo().isBefore(request.effectiveFrom())) {
                if (!existing.getEffectiveFrom().isBefore(request.effectiveFrom())) {
                    throw new BusinessRuleViolationException("ASSIGNMENT_OVERLAP",
                            "The new salary must start after " + existing.getEffectiveFrom() + ".");
                }
                existing.endOn(request.effectiveFrom().minusDays(1));
            }
        }
        assignments.save(new SalaryAssignment(employeeId, structure, request.basicSalary(), request.effectiveFrom()));
        assignments.flush();
        return get(employeeId);
    }

    @Transactional
    public PayrollResponses.EmployeePayroll addComponent(UUID employeeId, PayrollRequests.EmployeeComponentRequest request) {
        employee(employeeId);
        SalaryComponent component = components.findDetailed(request.componentId())
                .orElseThrow(() -> new ResourceNotFoundException("Component", request.componentId()));
        boolean overlapping = employeeComponents.findOfEmployee(employeeId).stream()
                .anyMatch(c -> c.getComponent().equals(component)
                        && (c.getEffectiveTo() == null || !c.getEffectiveTo().isBefore(request.effectiveFrom()))
                        && (request.effectiveTo() == null || !request.effectiveTo().isBefore(c.getEffectiveFrom())));
        if (overlapping) {
            throw new BusinessRuleViolationException("COMPONENT_OVERLAP",
                    component.getName() + " already applies to this employee in those dates: end it first.");
        }
        employeeComponents.save(new EmployeeComponent(employeeId, component, request.amount(), request.effectiveFrom(),
                request.effectiveTo(), request.note()));
        employeeComponents.flush();
        return get(employeeId);
    }

    @Transactional
    public PayrollResponses.EmployeePayroll endComponent(UUID employeeId, UUID id, LocalDate endDate) {
        EmployeeComponent component = employeeComponents.findOfEmployee(employeeId).stream().filter(c -> c.getId().equals(id))
                .findFirst().orElseThrow(() -> new ResourceNotFoundException("Employee component", id));
        component.endOn(endDate);
        return get(employeeId);
    }

    private HrApi.PayrollEmployee employee(UUID employeeId) {
        return hr.payrollEmployees().stream().filter(e -> e.id().equals(employeeId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Employee", employeeId));
    }

    private static PayrollResponses.EmployeeSalary summary(HrApi.PayrollEmployee e, List<SalaryAssignment> ofEmployee, int extras,
                                                           LocalDate today) {
        SalaryAssignment current = PayrollSetupUseCase.currentOf(ofEmployee, today)
                .orElse(ofEmployee.stream().filter(a -> a.getEffectiveFrom().isAfter(today)).findFirst().orElse(null));
        return new PayrollResponses.EmployeeSalary(e.id(), e.employeeNumber(), e.fullName(), e.departmentName(), e.status(),
                e.bankAccountNumber() != null, current == null ? null : toResponse(current), extras);
    }

    static PayrollResponses.Assignment toResponse(SalaryAssignment a) {
        return new PayrollResponses.Assignment(a.getId(), a.getStructure().getId(), a.getStructure().getName(), a.getBasicSalary(),
                a.getEffectiveFrom(), a.getEffectiveTo());
    }

    private static PayrollResponses.EmployeeComponent toResponse(EmployeeComponent c, LocalDate today) {
        return new PayrollResponses.EmployeeComponent(c.getId(), c.getComponent().getId(), c.getComponent().getCode(),
                c.getComponent().getName(), c.getComponent().getType().name(), c.getAmount(), c.getEffectiveFrom(),
                c.getEffectiveTo(), c.getNote(), c.validOn(today));
    }
}
