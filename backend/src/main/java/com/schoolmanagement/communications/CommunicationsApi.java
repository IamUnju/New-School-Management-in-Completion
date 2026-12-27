package com.schoolmanagement.communications;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Public API of the communications module. Works on the current school. */
public interface CommunicationsApi {

    /**
     * Queues a templated message in the outbox (sent by the dispatcher job with retries). Idempotent on
     * (type, sourceId): returns false when that message was already queued or has no recipient.
     */
    boolean queue(Message message);

    /** @param type notification type and template name, e.g. INVOICE_ISSUED */
    record Message(String type, UUID sourceId, String channel, Map<String, String> values, List<Recipient> recipients) {
    }

    record Recipient(UUID userId, String phone, String name) {
    }
}
