package com.schoolmanagement.finance.application.port;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

/** Renders a payment receipt as PDF. */
public interface ReceiptPdfPort {

    byte[] render(Receipt receipt);

    record Receipt(String schoolName, String schoolAddress, String schoolPhone, String receiptNumber,
                   OffsetDateTime issuedAt, String studentName, String admissionNumber, String className,
                   String controlNumber, String methodName, String reference, String payerName, BigDecimal amount,
                   String currencyCode, List<Line> lines, BigDecimal credit, BigDecimal balanceAfter, String status,
                   String receivedBy) {
    }

    record Line(String invoiceNumber, String description, BigDecimal amount) {
    }
}
