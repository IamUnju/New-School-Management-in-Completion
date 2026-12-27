package com.schoolmanagement.finance.application.dto.response;

/**
 * @param status  SENT (waiting for the payer to confirm on the phone) or COMPLETED (development gateway)
 * @param payment the recorded payment when COMPLETED
 */
public record MobilePaymentResponse(String status, String requestId, String controlNumber, String message,
                                    PaymentResponse payment) {
}
