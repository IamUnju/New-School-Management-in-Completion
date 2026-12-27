package com.schoolmanagement.accounting.application.dto.request;

import com.schoolmanagement.accounting.domain.model.AccountType;
import com.schoolmanagement.accounting.domain.model.CashAccount;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Request bodies of the accounting API. */
public final class AccountingRequests {

    private AccountingRequests() {
    }

    public record AccountRequest(
            @NotBlank @Size(max = 20) @Pattern(regexp = "[A-Za-z0-9.\\-]+", message = "letters, digits, dot or dash") String code,
            @NotBlank @Size(max = 150) String name,
            @NotNull AccountType type,
            UUID parentId,
            @Size(max = 255) String description,
            Boolean active) {
    }

    public record CategoryRequest(@NotBlank @Size(max = 100) String name, @NotNull UUID accountId) {
    }

    public record PeriodRequest(@NotBlank @Size(max = 50) String name, @NotNull LocalDate startDate, @NotNull LocalDate endDate) {
    }

    public record JournalLineRequest(
            @NotNull UUID accountId,
            @DecimalMin("0.00") @Digits(integer = 12, fraction = 2) BigDecimal debit,
            @DecimalMin("0.00") @Digits(integer = 12, fraction = 2) BigDecimal credit,
            @Size(max = 255) String description) {
    }

    public record ManualJournalRequest(
            @NotNull LocalDate date,
            @NotBlank @Size(max = 500) String description,
            @NotEmpty @Size(min = 2, max = 100) List<@Valid JournalLineRequest> lines) {
    }

    public record ReverseRequest(LocalDate date, @NotBlank @Size(max = 500) String reason) {
    }

    public record IncomeRequest(
            @NotNull UUID categoryId,
            @NotNull @DecimalMin("0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount,
            @NotNull LocalDate date,
            @NotNull CashAccount receivedInto,
            @Size(max = 100) String reference,
            @Size(max = 1000) String description) {
    }

    public record ExpenseRequestBody(
            @NotNull @DecimalMin("0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount,
            @NotBlank @Size(max = 2000) String purpose,
            UUID categoryId,
            LocalDate neededBy) {
    }

    public record DecisionRequest(@Size(max = 1000) String note) {
    }

    public record ExpenseRecordRequest(
            @NotNull UUID requestId,
            @NotNull UUID categoryId,
            @NotNull @DecimalMin("0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount,
            @NotNull LocalDate date,
            @Size(max = 150) String supplier,
            @Size(max = 2000) String description) {
    }

    public record ExpensePaymentRequest(
            @NotNull @DecimalMin("0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount,
            @NotNull LocalDate date,
            @NotNull CashAccount paidFrom,
            @Size(max = 100) String reference) {
    }

    public record BudgetRequest(@NotNull UUID academicYearId, @NotBlank @Size(max = 150) String name) {
    }

    public record BudgetLine(
            @NotNull UUID accountId,
            @NotNull @DecimalMin("0.00") @Digits(integer = 12, fraction = 2) BigDecimal amount,
            @Size(max = 255) String notes) {
    }

    public record BudgetUpdateRequest(@NotBlank @Size(max = 150) String name, @NotNull @Size(max = 300) List<@Valid BudgetLine> lines) {
    }
}
