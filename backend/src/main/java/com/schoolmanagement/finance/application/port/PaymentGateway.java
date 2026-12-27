package com.schoolmanagement.finance.application.port;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * A mobile-money / bank payment provider (aggregator such as Selcom, AzamPay or ClickPesa). The school asks it to
 * send a USSD push to the payer's phone; the provider later calls our webhook with the result.
 */
public interface PaymentGateway {

    /** Name used in the webhook path: /api/v1/payments/webhooks/{provider}. */
    String provider();

    PushResult requestPush(PushRequest request);

    /**
     * Verifies the callback's signature and reads it.
     *
     * @throws InvalidCallbackException when the signature is wrong or the body cannot be read
     */
    Callback readCallback(String rawBody, String signature);

    /** @param reference the student's control number, so the callback can be matched to the student */
    record PushRequest(String reference, BigDecimal amount, String currencyCode, String phoneE164, String methodCode,
                       String description) {
    }

    /**
     * @param completed     true when the provider confirmed the payment immediately (the development gateway)
     * @param transactionId the provider's transaction id when completed
     */
    record PushResult(String requestId, boolean completed, String transactionId, String message) {
    }

    /** @param methodCode CASH, BANK, MPESA, MIXX, AIRTEL, HALOPESA, GEPG */
    record Callback(String transactionId, String reference, BigDecimal amount, String phone, String payerName,
                    String methodCode, boolean successful, OffsetDateTime paidAt) {
    }

    class InvalidCallbackException extends RuntimeException {
        public InvalidCallbackException(String message) {
            super(message);
        }
    }
}
