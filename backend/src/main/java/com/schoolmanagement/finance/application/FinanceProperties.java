package com.schoolmanagement.finance.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * {@code app.finance.*}.
 *
 * @param invoiceDueDays     days after the term starts when an invoice is due if its fees have no due date
 * @param autoInvoicing      the daily job invoices the active term once it has started
 * @param gateway            mobile-money aggregator settings
 */
@ConfigurationProperties("app.finance")
public record FinanceProperties(Integer invoiceDueDays, Boolean autoInvoicing, Gateway gateway) {

    public FinanceProperties {
        invoiceDueDays = invoiceDueDays == null ? 30 : invoiceDueDays;
        autoInvoicing = autoInvoicing == null || autoInvoicing;
        gateway = gateway == null ? new Gateway(null, null, null, null, null, null) : gateway;
    }

    /**
     * @param provider      FAKE (development: a push request is paid at once) or AGGREGATOR
     * @param webhookSecret shared secret for the HMAC-SHA256 signature of callbacks (X-Signature header, hex)
     * @param baseUrl       aggregator API base URL
     * @param apiKey        aggregator API key
     * @param vendorId      aggregator account / vendor id
     * @param timeout       HTTP timeout for push requests
     */
    public record Gateway(String provider, String webhookSecret, String baseUrl, String apiKey, String vendorId,
                          Duration timeout) {
        public Gateway {
            provider = provider == null || provider.isBlank() ? "FAKE" : provider.trim().toUpperCase();
            webhookSecret = webhookSecret == null ? "" : webhookSecret;
            timeout = timeout == null ? Duration.ofSeconds(20) : timeout;
        }
    }
}
