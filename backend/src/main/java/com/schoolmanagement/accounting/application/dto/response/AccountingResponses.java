package com.schoolmanagement.accounting.application.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/** Response bodies of the accounting API. */
public final class AccountingResponses {

    private AccountingResponses() {
    }

    /** @param balance balance in the account's normal direction (debit for assets/expenses, credit otherwise) */
    public record Account(UUID id, String code, String name, String type, UUID parentId, String description, boolean active,
                          boolean system, BigDecimal balance) {
    }

    public record Category(UUID id, String name, UUID accountId, String accountCode, String accountName) {
    }

    public record Categories(List<Category> income, List<Category> expense) {
    }

    public record Period(UUID id, String name, LocalDate startDate, LocalDate endDate, String status, OffsetDateTime closedAt,
                         String closedByName, long journals) {
    }

    public record JournalSummary(UUID id, String referenceNumber, LocalDate date, String description, String sourceModule,
                                 UUID sourceId, String status, BigDecimal amount, UUID reversalOf, OffsetDateTime postedAt) {
    }

    public record JournalLine(UUID accountId, String accountCode, String accountName, BigDecimal debit, BigDecimal credit,
                              String description) {
    }

    public record Journal(UUID id, String referenceNumber, LocalDate date, String description, String sourceModule,
                          UUID sourceId, String status, String periodName, UUID reversalOf, UUID reversedBy,
                          OffsetDateTime postedAt, String createdByName, List<JournalLine> lines, BigDecimal totalDebit,
                          BigDecimal totalCredit) {
    }

    public record Income(UUID id, UUID categoryId, String categoryName, BigDecimal amount, LocalDate date, String receivedInto,
                         String reference, String description, UUID journalId, String journalReference, String createdByName) {
    }

    /** @param approval current step of the EXPENSE_APPROVAL workflow (pending only) */
    public record ExpenseRequest(UUID id, BigDecimal amount, String purpose, UUID categoryId, String categoryName,
                                 LocalDate neededBy, String status, UUID requestedBy, String requestedByName,
                                 OffsetDateTime createdAt, String decidedByName, OffsetDateTime decidedAt, String decisionNote,
                                 String waitingForRole, boolean recorded) {
    }

    public record ExpensePayment(UUID id, BigDecimal amount, LocalDate date, String paidFrom, String reference, UUID journalId,
                                 String journalReference) {
    }

    /** @param status UNPAID, PARTIALLY_PAID or PAID */
    public record Expense(UUID id, UUID requestId, UUID categoryId, String categoryName, BigDecimal amount, BigDecimal paid,
                          BigDecimal balance, String status, LocalDate date, String supplier, String description,
                          String createdByName, List<ExpensePayment> payments) {
    }

    public record BudgetLine(UUID accountId, String accountCode, String accountName, String accountType, BigDecimal amount,
                             String notes) {
    }

    public record Budget(UUID id, UUID academicYearId, String academicYearName, String name, String status, BigDecimal total,
                         String approvedByName, OffsetDateTime approvedAt, List<BudgetLine> lines) {
    }

    public record SetupResult(int accountsCreated, int accounts) {
    }
}
