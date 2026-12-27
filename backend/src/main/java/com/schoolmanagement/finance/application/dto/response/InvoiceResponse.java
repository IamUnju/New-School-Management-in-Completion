package com.schoolmanagement.finance.application.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record InvoiceResponse(UUID id, String invoiceNumber, UUID studentId, String studentName, String admissionNumber,
                              UUID academicYearId, UUID termId, String termName, LocalDate invoiceDate,
                              LocalDate dueDate, BigDecimal totalAmount, BigDecimal discountAmount, BigDecimal paidAmount,
                              BigDecimal balance, String status, List<Item> items) {

    public record Item(UUID id, String categoryName, String description, BigDecimal unitAmount,
                       BigDecimal discountAmount, BigDecimal totalAmount) {
    }
}
