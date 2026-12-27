package com.schoolmanagement.finance.application.dto.response;

import java.util.List;

/**
 * A child's fees as the parent portal shows them: the statement (balance, invoices, payments with receipts) and the
 * mobile money networks that can be used for "pay now".
 */
public record PortalFeesResponse(StatementResponse statement, List<PaymentMethodResponse> mobileMethods) {
}
