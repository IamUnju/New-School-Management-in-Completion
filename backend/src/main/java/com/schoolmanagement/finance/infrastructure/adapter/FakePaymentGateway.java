package com.schoolmanagement.finance.infrastructure.adapter;

import com.schoolmanagement.finance.application.FinanceProperties;
import com.schoolmanagement.finance.application.port.PaymentGateway;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.security.SecureRandom;

/**
 * Development gateway: a push request is "paid" immediately with a fake transaction id. Its callbacks use the
 * same signed JSON format as {@link AggregatorPaymentGateway} so the webhook can be exercised locally:
 * {"transactionId","reference","amount","phone","payerName","channel","result":"SUCCESS"|"FAILED","paidAt"}.
 */
@Component
class FakePaymentGateway implements PaymentGateway {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final String secret;
    private final JsonMapper json;

    FakePaymentGateway(FinanceProperties properties, JsonMapper json) {
        this.secret = properties.gateway().webhookSecret();
        this.json = json;
    }

    @Override
    public String provider() {
        return "FAKE";
    }

    @Override
    public PushResult requestPush(PushRequest request) {
        String transactionId = "FAKE" + System.currentTimeMillis() + String.format("%04d", RANDOM.nextInt(10_000));
        return new PushResult("REQ-" + transactionId, true, transactionId,
                "Development gateway: payment of " + request.amount().toPlainString() + " confirmed at once.");
    }

    @Override
    public Callback readCallback(String rawBody, String signature) {
        if (!WebhookSignatures.verify(secret, rawBody, signature)) {
            throw new InvalidCallbackException("Invalid signature");
        }
        return AggregatorPaymentGateway.parse(json, rawBody);
    }
}
