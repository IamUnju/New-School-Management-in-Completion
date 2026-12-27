package com.schoolmanagement.payroll.application.usecase;

import com.schoolmanagement.audit.ApprovalApi;
import com.schoolmanagement.audit.AuditAction;
import com.schoolmanagement.audit.AuditActivity;
import com.schoolmanagement.audit.AuditApi;
import com.schoolmanagement.hr.HrApi;
import com.schoolmanagement.payroll.application.dto.request.PayrollRequests;
import com.schoolmanagement.payroll.application.dto.response.PayrollResponses;
import com.schoolmanagement.payroll.domain.model.ComponentType;
import com.schoolmanagement.payroll.domain.model.EmployeeComponent;
import com.schoolmanagement.payroll.domain.model.PayrollPayment;
import com.schoolmanagement.payroll.domain.model.PayrollPeriod;
import com.schoolmanagement.payroll.domain.model.PayrollRecord;
import com.schoolmanagement.payroll.domain.model.PayrollRecordItem;
import com.schoolmanagement.payroll.domain.model.PayrollRun;
import com.schoolmanagement.payroll.domain.model.RunStatus;
import com.schoolmanagement.payroll.domain.model.SalaryAssignment;
import com.schoolmanagement.payroll.domain.model.SalaryComponent;
import com.schoolmanagement.payroll.domain.model.StructureComponent;
import com.schoolmanagement.payroll.domain.repository.EmployeeComponentRepository;
import com.schoolmanagement.payroll.domain.repository.PayrollPaymentRepository;
import com.schoolmanagement.payroll.domain.repository.PayrollPeriodRepository;
import com.schoolmanagement.payroll.domain.repository.PayrollRecordRepository;
import com.schoolmanagement.payroll.domain.repository.PayrollRunRepository;
import com.schoolmanagement.payroll.domain.repository.SalaryAssignmentRepository;
import com.schoolmanagement.payroll.domain.repository.SalaryComponentRepository;
import com.schoolmanagement.payroll.domain.repository.SalaryStructureRepository;
import com.schoolmanagement.payroll.domain.service.DefaultPayroll;
import com.schoolmanagement.payroll.domain.service.PayrollCalculator;
import com.schoolmanagement.payroll.events.PayrollApprovedEvent;
import com.schoolmanagement.payroll.events.PayrollPaidEvent;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.CurrentUser;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Pay periods and payroll runs: DRAFT → CALCULATED → APPROVED → PAID. Calculation covers every employee on the payroll
 * with a salary assignment in the period, applies the structure and employee components with the rates valid on the
 * period's last day, reduces basic pay for approved unpaid leave, and replaces the run's records (re-runnable until
 * approval). The run row is locked (SELECT ... FOR UPDATE) during calculation, approval and payment.
 */
@Service
public class PayrollRunUseCase {

    private final PayrollPeriodRepository periods;
    private final PayrollRunRepository runs;
    private final PayrollRecordRepository records;
    private final PayrollPaymentRepository payments;
    private final SalaryAssignmentRepository assignments;
    private final EmployeeComponentRepository employeeComponents;
    private final SalaryComponentRepository components;
    private final SalaryStructureRepository structures;
    private final HrApi hr;
    private final AuditApi audit;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final ApprovalApi approvals;

    public static final String ENTITY = "PayrollRun";

    public PayrollRunUseCase(PayrollPeriodRepository periods, PayrollRunRepository runs, PayrollRecordRepository records,
                             PayrollPaymentRepository payments, SalaryAssignmentRepository assignments,
                             EmployeeComponentRepository employeeComponents, SalaryComponentRepository components,
                             SalaryStructureRepository structures, HrApi hr, AuditApi audit,
                             ApplicationEventPublisher events, Clock clock, ApprovalApi approvals) {
        this.approvals = approvals;
        this.periods = periods;
        this.runs = runs;
        this.records = records;
        this.payments = payments;
        this.assignments = assignments;
        this.employeeComponents = employeeComponents;
        this.components = components;
        this.structures = structures;
        this.hr = hr;
        this.audit = audit;
        this.events = events;
        this.clock = clock;
    }

    // ---- periods

    @Transactional(readOnly = true)
    public List<PayrollResponses.Period> periods() {
        Map<UUID, List<PayrollRun>> runsByPeriod = runs.findAllWithPeriod().stream()
                .collect(Collectors.groupingBy(r -> r.getPeriod().getId()));
        return periods.findAllByOrderByStartDateDesc().stream().map(p -> new PayrollResponses.Period(p.getId(), p.getName(),
                p.getStartDate(), p.getEndDate(), p.getWorkingDays(), p.getStatus().name(),
                runsByPeriod.getOrDefault(p.getId(), List.of()).stream().map(this::summary).toList())).toList();
    }

    /** A pay month; working days default to Monday–Friday of the month. */
    @Transactional
    public PayrollResponses.Period createPeriod(PayrollRequests.PeriodRequest request) {
        YearMonth month = YearMonth.of(request.year(), request.month());
        if (periods.existsByStartDate(month.atDay(1))) {
            throw new BusinessRuleViolationException("PERIOD_EXISTS", "This pay month already exists.");
        }
        int days = request.workingDays() != null ? request.workingDays() : weekdays(month);
        PayrollPeriod period = periods.save(new PayrollPeriod(month, days));
        return periods().stream().filter(p -> p.id().equals(period.getId())).findFirst().orElseThrow();
    }

    @Transactional
    public PayrollResponses.Period setWorkingDays(UUID periodId, int days) {
        PayrollPeriod period = periods.findById(periodId).orElseThrow(() -> new ResourceNotFoundException("Pay period", periodId));
        boolean locked = runs.findByPeriod(periodId).stream()
                .anyMatch(r -> r.getStatus() == RunStatus.APPROVED || r.getStatus() == RunStatus.PAID);
        if (locked) {
            throw new BusinessRuleViolationException("RUN_LOCKED", "The payroll of this month is approved; working days cannot change.");
        }
        period.changeWorkingDays(days);
        return periods().stream().filter(p -> p.id().equals(periodId)).findFirst().orElseThrow();
    }

    static int weekdays(YearMonth month) {
        int count = 0;
        for (LocalDate d = month.atDay(1); !d.isAfter(month.atEndOfMonth()); d = d.plusDays(1)) {
            if (d.getDayOfWeek() != DayOfWeek.SATURDAY && d.getDayOfWeek() != DayOfWeek.SUNDAY) {
                count++;
            }
        }
        return count;
    }

    // ---- runs

    @Transactional
    public PayrollResponses.RunSummary createRun(UUID periodId) {
        PayrollPeriod period = periods.findById(periodId).orElseThrow(() -> new ResourceNotFoundException("Pay period", periodId));
        List<PayrollRun> existing = runs.findByPeriod(periodId);
        if (existing.stream().anyMatch(r -> r.getStatus() != RunStatus.CANCELLED)) {
            throw new BusinessRuleViolationException("RUN_EXISTS", "This month already has a payroll; cancel it to start again.");
        }
        int number = existing.stream().mapToInt(PayrollRun::getRunNumber).max().orElse(0) + 1;
        PayrollRun run = runs.save(new PayrollRun(period, number, OffsetDateTime.now(clock)));
        return summary(run);
    }

    @Transactional(readOnly = true)
    public PayrollResponses.RunSummary get(UUID runId) {
        return summary(require(runId));
    }

    @Transactional
    public PayrollResponses.Calculation calculate(UUID runId) {
        PayrollRun run = runs.lock(runId).orElseThrow(() -> new ResourceNotFoundException("Payroll run", runId));
        if (!run.calculable()) {
            throw new BusinessRuleViolationException("RUN_LOCKED", "An approved or paid payroll cannot be recalculated.");
        }
        PayrollPeriod period = run.getPeriod();
        LocalDate payDate = period.getEndDate();
        List<String> warnings = new ArrayList<>();

        SalaryComponent basic = components.findByCode(DefaultPayroll.BASIC)
                .orElseThrow(() -> new BusinessRuleViolationException("NO_BASIC_COMPONENT",
                        "Load the payroll defaults first (the BASIC component is missing)."));
        PayrollCalculator.Basic basicLine = new PayrollCalculator.Basic(basic.getId(), basic.getCode(), basic.getName());
        Map<UUID, SalaryComponent> allComponents = components.findAllWithRates().stream()
                .collect(Collectors.toMap(SalaryComponent::getId, Function.identity()));
        Map<UUID, List<StructureComponent>> structureItems = new HashMap<>();
        structures.findAllDetailed().forEach(s -> structureItems.put(s.getId(), List.copyOf(s.getComponents())));
        Map<UUID, List<SalaryAssignment>> assignmentsByEmployee = assignments.findAllWithStructure().stream()
                .filter(a -> a.overlaps(period.getStartDate(), period.getEndDate()))
                .collect(Collectors.groupingBy(SalaryAssignment::getEmployeeId));
        Map<UUID, List<EmployeeComponent>> ownByEmployee = employeeComponents.findAllWithComponent().stream()
                .filter(c -> c.validOn(payDate))
                .collect(Collectors.groupingBy(EmployeeComponent::getEmployeeId));
        Map<UUID, Integer> unpaid = hr.unpaidLeaveDays(period.getStartDate(), period.getEndDate());

        records.deleteItemsOfRun(runId);
        records.deleteByRun(runId);
        records.flush();

        int count = 0;
        for (HrApi.PayrollEmployee employee : hr.payrollEmployees()) {
            Optional<SalaryAssignment> assignment = assignmentsByEmployee.getOrDefault(employee.id(), List.of()).stream()
                    .max(Comparator.comparing(SalaryAssignment::getEffectiveFrom));
            if (assignment.isEmpty()) {
                warnings.add(employee.fullName() + " (" + employee.employeeNumber() + ") has no salary for this month and was left out.");
                continue;
            }
            Map<UUID, PayrollCalculator.Line> lines = new LinkedHashMap<>();
            for (StructureComponent item : structureItems.getOrDefault(assignment.get().getStructure().getId(), List.of())) {
                SalaryComponent c = allComponents.get(item.getComponent().getId());
                if (c != null && c.isActive() && !c.isBasic()) {
                    lines.put(c.getId(), line(c, item.getDefaultAmount(), payDate));
                }
            }
            for (EmployeeComponent own : ownByEmployee.getOrDefault(employee.id(), List.of())) {
                SalaryComponent c = allComponents.get(own.getComponent().getId());
                if (c != null && c.isActive() && !c.isBasic()) {
                    lines.put(c.getId(), line(c, own.getAmount(), payDate));
                }
            }
            for (PayrollCalculator.Line l : lines.values()) {
                if (l.rates().isEmpty() && l.amount() == null) {
                    warnings.add(l.name() + " has no rate valid on " + payDate + " for " + employee.fullName() + ".");
                }
            }
            int unpaidDays = unpaid.getOrDefault(employee.id(), 0);
            PayrollCalculator.Result result = PayrollCalculator.calculate(new PayrollCalculator.Input(basicLine,
                    assignment.get().getBasicSalary(), period.getWorkingDays(), BigDecimal.valueOf(unpaidDays),
                    List.copyOf(lines.values())));
            result.warnings().forEach(w -> warnings.add(employee.fullName() + ": " + w));
            if (employee.bankAccountNumber() == null) {
                warnings.add(employee.fullName() + " has no bank account number.");
            }
            PayrollRecord record = new PayrollRecord(run,
                    new PayrollRecord.Snapshot(employee.id(), employee.employeeNumber(), employee.fullName(), employee.departmentName(),
                            employee.bankName(), employee.bankAccountNumber()),
                    new PayrollRecord.Amounts(period.getWorkingDays(), BigDecimal.valueOf(unpaidDays), result.unpaidLeaveDeduction(),
                            result.basicSalary(), result.gross(), result.taxableIncome(), result.totalDeductions(), result.net(),
                            result.employerContributions()));
            result.items().forEach(i -> record.addItem(i.componentId(), i.code(), i.name(), i.type(), i.amount(), i.sortOrder()));
            records.save(record);
            count++;
        }
        if (count == 0) {
            warnings.add("No employee has a salary for this month: assign salaries first.");
        }
        run.calculated(CurrentUser.userId(), OffsetDateTime.now(clock));
        records.flush();
        PayrollResponses.RunSummary summary = summary(run);
        // the figures changed: earlier approvals no longer apply, and the new calculator becomes the requester
        approvals.cancel(ApprovalApi.PAYROLL_APPROVAL, ENTITY, runId);
        if (count > 0) {
            approvals.submit(ApprovalApi.PAYROLL_APPROVAL, ENTITY, runId, "Payroll " + period.getName() + ": " + count + " employee(s)",
                    summary.totalNet(), CurrentUser.userId());
        }
        return new PayrollResponses.Calculation(summary, warnings);
    }

    private static PayrollCalculator.Line line(SalaryComponent c, BigDecimal amount, LocalDate payDate) {
        return new PayrollCalculator.Line(c.getId(), c.getCode(), c.getName(), c.getType(), c.getCalculation(), c.isTaxable(),
                c.getSortOrder(), amount, c.ratesOn(payDate));
    }

    /**
     * Someone other than the person who calculated the payroll approves the current step of the PAYROLL_APPROVAL
     * workflow; the run is approved when the last step approves.
     */
    @Transactional
    public PayrollResponses.RunSummary approve(UUID runId) {
        PayrollRun run = runs.lock(runId).orElseThrow(() -> new ResourceNotFoundException("Payroll run", runId));
        List<PayrollRecord> list = records.findByRun(runId);
        if (list.isEmpty()) {
            throw new BusinessRuleViolationException("RUN_EMPTY", "The payroll has no employees: calculate it first.");
        }
        run.checkApprover(CurrentUser.userId());
        approvals.submit(ApprovalApi.PAYROLL_APPROVAL, ENTITY, runId, "Payroll " + run.getPeriod().getName() + ": "
                + list.size() + " employee(s)", sum(list, PayrollRecord::getNetSalary), run.getProcessedBy());
        approvals.decide(ApprovalApi.PAYROLL_APPROVAL, ENTITY, runId, true, null);
        return summary(run);
    }

    /** Approves the run once its workflow is fully approved (approval listener, same transaction). */
    @Transactional
    public void completeApproval(UUID runId, UUID by) {
        PayrollRun run = runs.lock(runId).orElseThrow(() -> new ResourceNotFoundException("Payroll run", runId));
        List<PayrollRecord> list = records.findByRun(runId);
        run.approve(by, OffsetDateTime.now(clock));
        BigDecimal net = sum(list, PayrollRecord::getNetSalary);
        audit.record(AuditActivity.of(TenantContext.requireSchoolId(), by, AuditAction.APPROVE, "payroll", "PayrollRun", runId)
                .withDetails(Map.of("period", run.getPeriod().getName(), "employees", list.size(), "totalNet", net.toPlainString())));
        events.publishEvent(new PayrollApprovedEvent(TenantContext.requireSchoolId(), runId, run.getPeriod().getName(), list.size(),
                net, by, clock.instant()));
    }

    @Transactional
    public PayrollResponses.RunSummary reopen(UUID runId) {
        PayrollRun run = runs.lock(runId).orElseThrow(() -> new ResourceNotFoundException("Payroll run", runId));
        run.reopen();
        audit.record(AuditActivity.of(TenantContext.requireSchoolId(), CurrentUser.userId(), AuditAction.REJECT, "payroll",
                "PayrollRun", runId).withDetails(Map.of("period", run.getPeriod().getName())));
        return summary(run);
    }

    /** Records the payment of every employee's net pay, closes the month and publishes {@link PayrollPaidEvent}. */
    @Transactional
    public PayrollResponses.RunSummary pay(UUID runId, PayrollRequests.PayRequest request) {
        PayrollRun run = runs.lock(runId).orElseThrow(() -> new ResourceNotFoundException("Payroll run", runId));
        UUID by = CurrentUser.userId();
        run.paid(by, request.paymentDate(), request.reference(), OffsetDateTime.now(clock));
        List<PayrollRecord> list = records.findByRun(runId);
        for (PayrollRecord record : list) {
            if (record.getNetSalary().signum() > 0) {
                payments.save(new PayrollPayment(record.getId(), run.getPaymentReference(), record.getNetSalary(), request.paymentDate()));
            }
        }
        Map<String, BigDecimal> byComponent = new TreeMap<>();
        list.forEach(r -> r.getItems().forEach(i -> byComponent.merge(i.getCode(), i.getAmount(), BigDecimal::add)));
        audit.record(AuditActivity.of(TenantContext.requireSchoolId(), by, AuditAction.UPDATE, "payroll", "PayrollRun", runId)
                .withDetails(Map.of("action", "PAID", "period", run.getPeriod().getName(),
                        "paymentDate", request.paymentDate().toString(), "totalNet", sum(list, PayrollRecord::getNetSalary).toPlainString())));
        events.publishEvent(new PayrollPaidEvent(TenantContext.requireSchoolId(), runId, run.getPeriod().getName(),
                request.paymentDate(), run.getPaymentReference(), list.size(), sum(list, PayrollRecord::getGrossSalary),
                sum(list, PayrollRecord::getTotalDeductions), sum(list, PayrollRecord::getNetSalary),
                sum(list, PayrollRecord::getEmployerContributions), byComponent, clock.instant()));
        return summary(run);
    }

    @Transactional
    public PayrollResponses.RunSummary cancel(UUID runId, String reason) {
        PayrollRun run = runs.lock(runId).orElseThrow(() -> new ResourceNotFoundException("Payroll run", runId));
        run.cancel(reason);
        approvals.cancel(ApprovalApi.PAYROLL_APPROVAL, ENTITY, runId);
        return summary(run);
    }

    // ---- records

    @Transactional(readOnly = true)
    public List<PayrollResponses.Record> records(UUID runId) {
        PayrollRun run = require(runId);
        return records.findByRun(runId).stream().map(r -> toResponse(r, run)).toList();
    }

    @Transactional(readOnly = true)
    public PayrollResponses.Record record(UUID recordId) {
        PayrollRecord record = records.findDetailed(recordId).orElseThrow(() -> new ResourceNotFoundException("Payroll record", recordId));
        return toResponse(record, record.getRun());
    }

    /** Paid payslips of an employee, newest first. */
    @Transactional(readOnly = true)
    public List<PayrollResponses.Record> paidOfEmployee(UUID employeeId) {
        return records.findPaidOfEmployee(employeeId).stream().map(r -> toResponse(r, r.getRun())).toList();
    }

    PayrollRun require(UUID runId) {
        return runs.findDetailed(runId).orElseThrow(() -> new ResourceNotFoundException("Payroll run", runId));
    }

    static PayrollResponses.Record toResponse(PayrollRecord r, PayrollRun run) {
        return new PayrollResponses.Record(r.getId(), run.getId(), run.getPeriod().getName(), run.getStatus().name(), r.getEmployeeId(),
                r.getEmployeeNumber(), r.getEmployeeName(), r.getDepartmentName(), r.getBankName(), r.getBankAccountNumber(),
                r.getWorkingDays() == null ? 0 : r.getWorkingDays(), r.getUnpaidLeaveDays(), r.getUnpaidLeaveDeduction(),
                r.getBasicSalary(), r.getGrossSalary(), r.getTaxableIncome(), r.getTotalDeductions(), r.getNetSalary(),
                r.getEmployerContributions(),
                r.getItems().stream().sorted(Comparator.comparingInt(PayrollRecordItem::getSortOrder))
                        .map(i -> new PayrollResponses.Item(i.getCode(), i.getName(), i.getType() == null ? null : i.getType().name(),
                                i.getAmount()))
                        .toList());
    }

    private PayrollResponses.RunSummary summary(PayrollRun run) {
        List<PayrollRecord> list = run.getStatus() == RunStatus.DRAFT ? List.of() : records.findByRun(run.getId());
        UUID me = CurrentUser.findUserId().orElse(null);
        return new PayrollResponses.RunSummary(run.getId(), run.getPeriod().getId(), run.getPeriod().getName(),
                run.getPeriod().getStartDate(), run.getRunNumber(), run.getStatus().name(), list.size(),
                sum(list, PayrollRecord::getGrossSalary), sum(list, PayrollRecord::getTotalDeductions),
                sum(list, PayrollRecord::getNetSalary), sum(list, PayrollRecord::getEmployerContributions), run.getCalculatedAt(),
                run.getApprovedAt(), run.getPaidAt(), run.getPaymentDate(), run.getPaymentReference(),
                me != null && me.equals(run.getProcessedBy()), run.getNotes());
    }

    static BigDecimal sum(List<PayrollRecord> list, Function<PayrollRecord, BigDecimal> field) {
        return list.stream().map(field).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, java.math.RoundingMode.HALF_UP);
    }

    /** Items of a type summed by component code (statutory summary). */
    static Map<String, BigDecimal> totals(List<PayrollRecord> list, ComponentType type) {
        Map<String, BigDecimal> totals = new TreeMap<>();
        list.forEach(r -> r.getItems().stream().filter(i -> i.getType() == type)
                .forEach(i -> totals.merge(i.getCode(), i.getAmount(), BigDecimal::add)));
        return totals;
    }
}
