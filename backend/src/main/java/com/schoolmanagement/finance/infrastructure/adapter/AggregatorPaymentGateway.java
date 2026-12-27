package com.schoolmanagement.finance.infrastructure.adapter;

import com.schoolmanagement.finance.application.FinanceProperties;
import com.schoolmanagement.finance.application.port.PaymentGateway;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Adapter for a mobile-money aggregator (Selcom / AzamPay / ClickPesa style). A push request posts
 * {@code {vendor, orderId, reference, amount, currency, msisdn, channel, description}} to {@code <baseUrl>/checkout/push}
 * with the API key; the aggregator sends a USSD prompt to the payer and later calls our webhook with a body signed
 * by HMAC-SHA256 (hex, header X-Signature). Each real provider maps its own field names in {@link #parse}.
 */
@Component
class AggregatorPaymentGateway implements PaymentGateway {

    private static final Logger log = LoggerFactory.getLogger(AggregatorPaymentGateway.class);

    private final FinanceProperties.Gateway config;
    private final JsonMapper json;
    private final RestClient client;

    AggregatorPaymentGateway(FinanceProperties properties, JsonMapper json) {
        this.config = properties.gateway();
        this.json = json;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(config.timeout());
        factory.setReadTimeout(config.timeout());
        this.client = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public String provider() {
        return "AGGREGATOR";
    }

    @Override
    public PushResult requestPush(PushRequest request) {
        if (config.baseUrl() == null || config.baseUrl().isBlank() || config.apiKey() == null || config.apiKey().isBlank()) {
            throw new BusinessRuleViolationException("GATEWAY_NOT_CONFIGURED",
                    "The mobile money gateway is not configured (PAYMENT_GATEWAY_BASE_URL, PAYMENT_GATEWAY_API_KEY).");
        }
        String orderId = UUID.randomUUID().toString();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("vendor", config.vendorId());
        body.put("orderId", orderId);
        body.put("reference", request.reference());
        body.put("amount", request.amount().toPlainString());
        body.put("currency", request.currencyCode());
        body.put("msisdn", request.phoneE164().replace("+", ""));
        body.put("channel", request.methodCode());
        body.put("description", request.description());
        try {
            String response = client.post().uri(config.baseUrl().replaceAll("/+$", "") + "/checkout/push")
                    .header("Authorization", "Bearer " + config.apiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(json.writeValueAsString(body))
                    .retrieve().body(String.class);
            JsonNode node = response == null ? json.createObjectNode() : json.readTree(response);
            return new PushResult(node.path("requestId").asString(orderId), false, null,
                    node.path("message").asString("Payment request sent. The payer confirms on the phone."));
        } catch (RestClientException e) {
            log.warn("Mobile money push failed: {}", e.getMessage());
            throw new BusinessRuleViolationException("GATEWAY_UNAVAILABLE",
                    "The mobile money service did not accept the request. Try again or record the payment manually.");
        }
    }

    @Override
    public Callback readCallback(String rawBody, String signature) {
        if (!WebhookSignatures.verify(config.webhookSecret(), rawBody, signature)) {
            throw new InvalidCallbackException("Invalid signature");
        }
        return parse(json, rawBody);
    }

    /** Canonical callback fields; aggregator-specific names (transid, msisdn, result) are accepted as well. */
    static Callback parse(JsonMapper json, String rawBody) {
        JsonNode node;
        try {
            node = json.readTree(rawBody);
        } catch (RuntimeException e) {
            throw new InvalidCallbackException("Unreadable callback body");
        }
        String transactionId = first(node, "transactionId", "transid");
        String reference = first(node, "reference", "utilityref", "controlNumber");
        String amount = first(node, "amount");
        if (transactionId == null || reference == null || amount == null) {
            throw new InvalidCallbackException("The callback needs transactionId, reference and amount");
        }
        BigDecimal value;
        try {
            value = new BigDecimal(amount);
        } catch (NumberFormatException e) {
            throw new InvalidCallbackException("Invalid amount");
        }
        String result = first(node, "result", "status");
        String paidAt = first(node, "paidAt");
        return new Callback(transactionId, reference.trim(), value, first(node, "phone", "msisdn"),
                first(node, "payerName"), first(node, "channel"),
                result != null && (result.equalsIgnoreCase("SUCCESS") || result.equalsIgnoreCase("COMPLETED")),
                paidAt == null ? null : java.time.OffsetDateTime.parse(paidAt));
    }

    private static String first(JsonNode node, String... names) {
        for (String name : names) {
            if (node.hasNonNull(name) && !node.path(name).asString("").isBlank()) {
                return node.path(name).asString();
            }
        }
        return null;
    }
}
