package com.schoolmanagement.payroll.application.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Responses of the payroll screens. */
public final class PayrollResponses {

    private PayrollResponses() {
    }

    public record Rate(LocalDate effectiveFrom, LocalDate effectiveTo, BigDecimal lowerBound, BigDecimal upperBound,
                       BigDecimal fixedAmount, BigDecimal ratePercent) {
    }

    public record Component(UUID id, String code, String name, String type, String calculation, boolean taxable,
                            boolean statutory, boolean active, int sortOrder, List<Rate> rates) {
    }

    public record StructureItem(UUID componentId, String code, String name, String type, BigDecimal defaultAmount) {
    }

    public record Structure(UUID id, String name, String description, boolean active, List<StructureItem> components,
                            long employees) {
    }

    public record Assignment(UUID id, UUID structureId, String structureName, BigDecimal basicSalary, LocalDate effectiveFrom,
                             LocalDate effectiveTo) {
    }

    public record EmployeeComponent(UUID id, UUID componentId, String code, String name, String type, BigDecimal amount,
                                    LocalDate effectiveFrom, LocalDate effectiveTo, String note, boolean current) {
    }

    /** One line of the salaries list. */
    public record EmployeeSalary(UUID employeeId, String employeeNumber, String employeeName, String departmentName,
                                 String status, boolean bankAccount, Assignment current, int extraComponents) {
    }

    public record EmployeePayroll(EmployeeSalary employee, List<Assignment> assignments, List<EmployeeComponent> components) {
    }

    public record RunSummary(UUID id, UUID periodId, String periodName, LocalDate periodStart, int runNumber, String status,
                             int employees, BigDecimal totalGross, BigDecimal totalDeductions, BigDecimal totalNet,
                             BigDecimal totalEmployerContributions, OffsetDateTime calculatedAt, OffsetDateTime approvedAt,
                             OffsetDateTime paidAt, LocalDate paymentDate, String paymentReference, boolean calculatedByMe,
                             String notes) {
    }

    public record Period(UUID id, String name, LocalDate startDate, LocalDate endDate, int workingDays, String status,
                         List<RunSummary> runs) {
    }

    public record Calculation(RunSummary run, List<String> warnings) {
    }

    public record Item(String code, String name, String type, BigDecimal amount) {
    }

    public record Record(UUID id, UUID runId, String periodName, String runStatus, UUID employeeId, String employeeNumber,
                         String employeeName, String departmentName, String bankName, String bankAccountNumber,
                         int workingDays, BigDecimal unpaidLeaveDays, BigDecimal unpaidLeaveDeduction, BigDecimal basicSalary,
                         BigDecimal grossSalary, BigDecimal taxableIncome, BigDecimal totalDeductions, BigDecimal netSalary,
                         BigDecimal employerContributions, List<Item> items) {
    }

    public record StatutoryLine(String code, String name, String type, int employees, BigDecimal total) {
    }

    public record StatutoryEmployee(String employeeNumber, String employeeName, String tinNumber, String nssfNumber,
                                    BigDecimal grossSalary, Map<String, BigDecimal> amounts) {
    }

    public record Statutory(UUID runId, String periodName, String status, List<StatutoryLine> lines,
                            List<StatutoryEmployee> employees) {
    }
}
