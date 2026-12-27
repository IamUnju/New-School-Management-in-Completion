package com.schoolmanagement.payroll;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Public API of the payroll module. Works on the current school. */
public interface PayrollApi {

    /** The records of a PAID run (for salary SMS). */
    List<PaidRecord> paidRecords(UUID runId);

    /** Totals of a PAID run per component (accounting journal): type is EARNING, DEDUCTION or EMPLOYER_CONTRIBUTION. */
    List<ComponentTotal> componentTotals(UUID runId);

    /** Totals of a PAID run (accounting journal). Empty when the run is not paid. */
    java.util.Optional<RunTotals> paidRunTotals(UUID runId);

    record ComponentTotal(String code, String name, String type, BigDecimal amount) {
    }

    record RunTotals(UUID runId, String periodName, java.time.LocalDate paymentDate, String reference, BigDecimal gross,
                     BigDecimal deductions, BigDecimal net, BigDecimal employerContributions) {
    }

    record PaidRecord(UUID recordId, UUID employeeId, String employeeName, String phone, BigDecimal netSalary,
                      String periodName, String reference) {
    }
}
