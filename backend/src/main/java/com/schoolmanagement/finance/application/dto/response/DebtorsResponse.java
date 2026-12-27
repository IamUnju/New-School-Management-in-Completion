package com.schoolmanagement.finance.application.dto.response;

import com.schoolmanagement.shared.web.PageResponse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Students who owe fees, with ageing by days past the due date. */
public record DebtorsResponse(Summary summary, PageResponse<Debtor> debtors) {

    public record Ageing(BigDecimal notDue, BigDecimal days1To30, BigDecimal days31To60, BigDecimal days61To90,
                         BigDecimal over90) {
    }

    public record Summary(int students, BigDecimal totalOutstanding, Ageing ageing) {
    }

    public record Debtor(UUID studentId, String studentName, String admissionNumber, UUID classId, String className,
                         String contactName, String contactPhone, int openInvoices, LocalDate oldestDueDate,
                         int daysOverdue, BigDecimal balance, Ageing ageing) {
    }
}
