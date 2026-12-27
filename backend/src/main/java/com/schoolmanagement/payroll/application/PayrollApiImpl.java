package com.schoolmanagement.payroll.application;

import com.schoolmanagement.hr.HrApi;
import com.schoolmanagement.payroll.PayrollApi;
import com.schoolmanagement.payroll.domain.model.RunStatus;
import com.schoolmanagement.payroll.domain.repository.PayrollRecordRepository;
import com.schoolmanagement.payroll.domain.repository.PayrollRunRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
class PayrollApiImpl implements PayrollApi {

    private final PayrollRunRepository runs;
    private final PayrollRecordRepository records;
    private final HrApi hr;

    PayrollApiImpl(PayrollRunRepository runs, PayrollRecordRepository records, HrApi hr) {
        this.runs = runs;
        this.records = records;
        this.hr = hr;
    }

    @Override
    public List<PaidRecord> paidRecords(UUID runId) {
        var run = runs.findDetailed(runId).filter(r -> r.getStatus() == RunStatus.PAID).orElse(null);
        if (run == null) {
            return List.of();
        }
        var list = records.findByRun(runId);
        Map<UUID, HrApi.EmployeeSummary> people = hr.findEmployees(list.stream().map(r -> r.getEmployeeId()).toList()).stream()
                .collect(Collectors.toMap(HrApi.EmployeeSummary::id, Function.identity()));
        String reference = run.getPaymentReference() != null ? run.getPaymentReference() : run.getPeriod().getName();
        return list.stream().filter(r -> r.getNetSalary().signum() > 0)
                .map(r -> new PaidRecord(r.getId(), r.getEmployeeId(), r.getEmployeeName(),
                        people.containsKey(r.getEmployeeId()) ? people.get(r.getEmployeeId()).phone() : null, r.getNetSalary(),
                        run.getPeriod().getName(), reference))
                .toList();
    }

    @Override
    public List<ComponentTotal> componentTotals(UUID runId) {
        if (paidRunTotals(runId).isEmpty()) {
            return List.of();
        }
        Map<String, ComponentTotal> totals = new java.util.TreeMap<>();
        for (var record : records.findByRun(runId)) {
            for (var item : record.getItems()) {
                String type = item.getType() == null ? "EARNING" : item.getType().name();
                totals.merge(item.getCode() + "|" + type, new ComponentTotal(item.getCode(), item.getName(), type, item.getAmount()),
                        (a, b) -> new ComponentTotal(a.code(), a.name(), a.type(), a.amount().add(b.amount())));
            }
        }
        return List.copyOf(totals.values());
    }

    @Override
    public java.util.Optional<RunTotals> paidRunTotals(UUID runId) {
        return runs.findDetailed(runId).filter(r -> r.getStatus() == RunStatus.PAID).map(run -> {
            var list = records.findByRun(runId);
            java.math.BigDecimal gross = java.math.BigDecimal.ZERO, deductions = java.math.BigDecimal.ZERO,
                    net = java.math.BigDecimal.ZERO, employer = java.math.BigDecimal.ZERO;
            for (var r : list) {
                gross = gross.add(r.getGrossSalary());
                deductions = deductions.add(r.getTotalDeductions());
                net = net.add(r.getNetSalary());
                employer = employer.add(r.getEmployerContributions());
            }
            return new RunTotals(runId, run.getPeriod().getName(), run.getPaymentDate(), run.getPaymentReference(), gross,
                    deductions, net, employer);
        });
    }
}
