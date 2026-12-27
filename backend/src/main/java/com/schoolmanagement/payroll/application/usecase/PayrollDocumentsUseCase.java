package com.schoolmanagement.payroll.application.usecase;

import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.hr.HrApi;
import com.schoolmanagement.payroll.application.dto.response.PayrollResponses;
import com.schoolmanagement.payroll.domain.model.PayrollRecord;
import com.schoolmanagement.payroll.domain.model.PayrollRun;
import com.schoolmanagement.payroll.domain.model.RunStatus;
import com.schoolmanagement.payroll.domain.model.SalaryComponent;
import com.schoolmanagement.payroll.domain.repository.PayrollRecordRepository;
import com.schoolmanagement.payroll.domain.repository.SalaryComponentRepository;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.pdf.HtmlPdfRenderer;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Payslip PDFs (one, or a whole run), the bank payment file (CSV) and the statutory summary. */
@Service
public class PayrollDocumentsUseCase {

    public record Document(String filename, String contentType, byte[] content) {
    }

    private final PayrollRunUseCase runs;
    private final PayrollRecordRepository records;
    private final SalaryComponentRepository components;
    private final HrApi hr;
    private final CoreApi core;
    private final HtmlPdfRenderer pdf;

    public PayrollDocumentsUseCase(PayrollRunUseCase runs, PayrollRecordRepository records, SalaryComponentRepository components,
                                   HrApi hr, CoreApi core, HtmlPdfRenderer pdf) {
        this.runs = runs;
        this.records = records;
        this.components = components;
        this.hr = hr;
        this.core = core;
        this.pdf = pdf;
    }

    public record Slip(PayrollResponses.Record r, List<PayrollResponses.Item> earnings, List<PayrollResponses.Item> deductions,
                       List<PayrollResponses.Item> employer) {
    }

    @Transactional(readOnly = true)
    public Document payslip(UUID recordId) {
        PayrollResponses.Record record = runs.record(recordId);
        return new Document("payslip-" + safe(record.employeeNumber()) + "-" + safe(record.periodName()) + ".pdf", "application/pdf",
                render(List.of(record)));
    }

    @Transactional(readOnly = true)
    public Document payslips(UUID runId) {
        List<PayrollResponses.Record> list = runs.records(runId);
        if (list.isEmpty()) {
            throw new BusinessRuleViolationException("RUN_EMPTY", "The payroll has no records: calculate it first.");
        }
        return new Document("payslips-" + safe(list.getFirst().periodName()) + ".pdf", "application/pdf", render(list));
    }

    /** One line per employee with net pay to transfer; employees without an account are marked MISSING. */
    @Transactional(readOnly = true)
    public Document bankFile(UUID runId) {
        PayrollRun run = runs.require(runId);
        if (run.getStatus() != RunStatus.APPROVED && run.getStatus() != RunStatus.PAID) {
            throw new BusinessRuleViolationException("RUN_NOT_APPROVED", "The bank file is available once the payroll is approved.");
        }
        StringBuilder csv = new StringBuilder("Employee number,Employee name,Bank,Account number,Amount,Reference\n");
        String reference = run.getPaymentReference() != null ? run.getPaymentReference() : "SALARY " + run.getPeriod().getName();
        for (PayrollRecord r : records.findByRun(runId)) {
            if (r.getNetSalary().signum() <= 0) {
                continue;
            }
            csv.append(cell(r.getEmployeeNumber())).append(',').append(cell(r.getEmployeeName())).append(',')
                    .append(cell(r.getBankName() == null ? "" : r.getBankName())).append(',')
                    .append(cell(r.getBankAccountNumber() == null ? "MISSING" : r.getBankAccountNumber())).append(',')
                    .append(r.getNetSalary().toPlainString()).append(',').append(cell(reference)).append('\n');
        }
        return new Document("bank-payments-" + safe(run.getPeriod().getName()) + ".csv", "text/csv",
                csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    /** Totals of every statutory component (PAYE, NSSF, WCF, SDL, HESLB …) with each employee's amounts. */
    @Transactional(readOnly = true)
    public PayrollResponses.Statutory statutory(UUID runId) {
        PayrollRun run = runs.require(runId);
        Map<UUID, SalaryComponent> statutory = components.findAllWithRates().stream().filter(SalaryComponent::isStatutory)
                .collect(Collectors.toMap(SalaryComponent::getId, Function.identity()));
        List<PayrollRecord> list = records.findByRun(runId);
        Map<String, PayrollResponses.StatutoryLine> lines = new LinkedHashMap<>();
        statutory.values().stream().sorted(java.util.Comparator.comparingInt(SalaryComponent::getSortOrder)).forEach(c -> {
            List<BigDecimal> amounts = list.stream().flatMap(r -> r.getItems().stream())
                    .filter(i -> i.getComponentId().equals(c.getId())).map(i -> i.getAmount()).toList();
            if (!amounts.isEmpty()) {
                lines.put(c.getCode(), new PayrollResponses.StatutoryLine(c.getCode(), c.getName(), c.getType().name(),
                        (int) amounts.stream().filter(a -> a.signum() > 0).count(),
                        amounts.stream().reduce(BigDecimal.ZERO, BigDecimal::add)));
            }
        });
        Map<UUID, HrApi.PayrollEmployee> people = hr.payrollEmployees().stream()
                .collect(Collectors.toMap(HrApi.PayrollEmployee::id, Function.identity()));
        Set<UUID> statutoryIds = statutory.keySet();
        List<PayrollResponses.StatutoryEmployee> employees = new ArrayList<>();
        for (PayrollRecord r : list) {
            Map<String, BigDecimal> amounts = new LinkedHashMap<>();
            r.getItems().stream().filter(i -> statutoryIds.contains(i.getComponentId()))
                    .forEach(i -> amounts.put(i.getCode(), i.getAmount()));
            HrApi.PayrollEmployee p = people.get(r.getEmployeeId());
            employees.add(new PayrollResponses.StatutoryEmployee(r.getEmployeeNumber(), r.getEmployeeName(),
                    p == null ? null : p.tinNumber(), p == null ? null : p.nssfNumber(), r.getGrossSalary(), amounts));
        }
        return new PayrollResponses.Statutory(runId, run.getPeriod().getName(), run.getStatus().name(), List.copyOf(lines.values()),
                employees);
    }

    @Transactional(readOnly = true)
    public Document statutoryCsv(UUID runId) {
        PayrollResponses.Statutory summary = statutory(runId);
        List<String> codes = summary.lines().stream().map(PayrollResponses.StatutoryLine::code).toList();
        StringBuilder csv = new StringBuilder("Employee number,Employee name,TIN,NSSF number,Gross pay");
        codes.forEach(c -> csv.append(',').append(c));
        csv.append('\n');
        for (PayrollResponses.StatutoryEmployee e : summary.employees()) {
            csv.append(cell(e.employeeNumber())).append(',').append(cell(e.employeeName())).append(',')
                    .append(cell(e.tinNumber() == null ? "" : e.tinNumber())).append(',')
                    .append(cell(e.nssfNumber() == null ? "" : e.nssfNumber())).append(',').append(e.grossSalary().toPlainString());
            codes.forEach(c -> csv.append(',').append(e.amounts().getOrDefault(c, BigDecimal.ZERO).toPlainString()));
            csv.append('\n');
        }
        csv.append("TOTAL,,,,").append(summary.employees().stream().map(PayrollResponses.StatutoryEmployee::grossSalary)
                .reduce(BigDecimal.ZERO, BigDecimal::add).toPlainString());
        summary.lines().forEach(l -> csv.append(',').append(l.total().toPlainString()));
        csv.append('\n');
        return new Document("statutory-" + safe(summary.periodName()) + ".csv", "text/csv", csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    private byte[] render(List<PayrollResponses.Record> list) {
        List<Slip> slips = list.stream().map(r -> new Slip(r,
                shown(r, "EARNING"), shown(r, "DEDUCTION"), shown(r, "EMPLOYER_CONTRIBUTION"))).toList();
        CoreApi.SchoolSummary school = core.findSchool(TenantContext.requireSchoolId()).orElseThrow();
        return pdf.render("payslip", Map.of("slips", slips, "schoolName", school.name(), "currency", school.currencyCode(),
                "title", slips.size() == 1 ? "Payslip " + list.getFirst().employeeName() : "Payslips"));
    }

    /** Payslip lines of a type; zero lines are left out (basic pay always shows). */
    private static List<PayrollResponses.Item> shown(PayrollResponses.Record r, String type) {
        return r.items().stream().filter(i -> type.equals(i.type()))
                .filter(i -> i.amount().signum() != 0 || "BASIC".equals(i.code())).toList();
    }

    /** CSV cell, quoted when needed; leading = + - @ are neutralised against spreadsheet formula injection. */
    static String cell(String value) {
        String v = value == null ? "" : value;
        if (!v.isEmpty() && "=+-@".indexOf(v.charAt(0)) >= 0) {
            v = "'" + v;
        }
        return v.contains(",") || v.contains("\"") || v.contains("\n") ? "\"" + v.replace("\"", "\"\"") + "\"" : v;
    }

    private static String safe(String value) {
        return value == null ? "payroll" : value.replaceAll("[^A-Za-z0-9._-]+", "-");
    }
}
