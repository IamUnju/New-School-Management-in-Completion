package com.schoolmanagement.finance.application.dto.response;

import java.math.BigDecimal;

/**
 * @param created          invoices issued now
 * @param alreadyInvoiced  students who already had an invoice for the term (skipped: generation is idempotent)
 * @param withoutStructure students whose grade level has no ACTIVE fee structure for the year
 * @param nothingToBill    students with nothing to charge for the term
 */
public record InvoiceGenerationResponse(int created, int alreadyInvoiced, int withoutStructure, int nothingToBill,
                                        BigDecimal totalBilled) {
}
