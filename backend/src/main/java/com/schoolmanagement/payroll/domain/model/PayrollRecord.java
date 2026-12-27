package com.schoolmanagement.payroll.domain.model;

import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * One employee's pay in one run, with a snapshot of their name, department and bank account, so a payslip never
 * changes when the set-up changes later. net = gross − deductions (database check).
 */
@Entity
@Table(schema = "payroll", name = "payroll_records")
@AttributeOverride(name = "id", column = @Column(name = "payroll_record_id"))
@Getter
public class PayrollRecord extends TenantOwnedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payroll_run_id", nullable = false, updatable = false)
    private PayrollRun run;

    @Column(name = "employee_id", nullable = false, updatable = false)
    private UUID employeeId;

    @Column(name = "employee_number")
    private String employeeNumber;

    @Column(name = "employee_name")
    private String employeeName;

    @Column(name = "department_name")
    private String departmentName;

    @Column(name = "bank_name")
    private String bankName;

    @Column(name = "bank_account_number")
    private String bankAccountNumber;

    @Column(name = "working_days")
    private Short workingDays;

    @Column(name = "unpaid_leave_days", nullable = false)
    private BigDecimal unpaidLeaveDays;

    @Column(name = "unpaid_leave_deduction", nullable = false)
    private BigDecimal unpaidLeaveDeduction;

    @Column(name = "basic_salary", nullable = false)
    private BigDecimal basicSalary;

    @Column(name = "gross_salary", nullable = false)
    private BigDecimal grossSalary;

    @Column(name = "taxable_income", nullable = false)
    private BigDecimal taxableIncome;

    @Column(name = "total_deductions", nullable = false)
    private BigDecimal totalDeductions;

    @Column(name = "net_salary", nullable = false)
    private BigDecimal netSalary;

    @Column(name = "employer_contributions", nullable = false)
    private BigDecimal employerContributions;

    @OneToMany(mappedBy = "record", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder")
    private List<PayrollRecordItem> items = new ArrayList<>();

    protected PayrollRecord() {
    }

    public record Snapshot(UUID employeeId, String employeeNumber, String employeeName, String departmentName,
                           String bankName, String bankAccountNumber) {
    }

    public record Amounts(int workingDays, BigDecimal unpaidLeaveDays, BigDecimal unpaidLeaveDeduction, BigDecimal basic,
                          BigDecimal gross, BigDecimal taxableIncome, BigDecimal deductions, BigDecimal net,
                          BigDecimal employerContributions) {
    }

    public PayrollRecord(PayrollRun run, Snapshot who, Amounts amounts) {
        this.run = run;
        this.employeeId = who.employeeId();
        this.employeeNumber = who.employeeNumber();
        this.employeeName = who.employeeName();
        this.departmentName = who.departmentName();
        this.bankName = who.bankName();
        this.bankAccountNumber = who.bankAccountNumber();
        this.workingDays = (short) amounts.workingDays();
        this.unpaidLeaveDays = amounts.unpaidLeaveDays();
        this.unpaidLeaveDeduction = amounts.unpaidLeaveDeduction();
        this.basicSalary = amounts.basic();
        this.grossSalary = amounts.gross();
        this.taxableIncome = amounts.taxableIncome();
        this.totalDeductions = amounts.deductions();
        this.netSalary = amounts.net();
        this.employerContributions = amounts.employerContributions();
    }

    public void addItem(UUID componentId, String code, String name, ComponentType type, BigDecimal amount, int sortOrder) {
        items.add(new PayrollRecordItem(this, componentId, code, name, type, amount, sortOrder));
    }
}
