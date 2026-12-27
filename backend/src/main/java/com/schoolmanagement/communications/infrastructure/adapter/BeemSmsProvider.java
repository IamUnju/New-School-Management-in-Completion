package com.schoolmanagement.communications.infrastructure.adapter;

import com.schoolmanagement.communications.application.CommunicationsProperties;
import com.schoolmanagement.communications.application.port.SmsProvider;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/** Beem Africa SMS (https://apisms.beem.africa/v1/send, Basic auth with API key and secret). */
class BeemSmsProvider implements SmsProvider {

    private final CommunicationsProperties.Beem config;
    private final String senderId;
    private final RestClient client;
    private final JsonMapper json;

    BeemSmsProvider(CommunicationsProperties.Beem config, String senderId, RestClient client, JsonMapper json) {
        if (config.apiKey() == null || config.apiKey().isBlank() || config.secretKey() == null || config.secretKey().isBlank()) {
            throw new IllegalStateException("SMS_PROVIDER=beem needs BEEM_API_KEY and BEEM_SECRET_KEY");
        }
        this.config = config;
        this.senderId = senderId;
        this.client = client;
        this.json = json;
    }

    @Override
    public String name() {
        return "beem";
    }

    @Override
    public SmsResult send(String phoneE164, String message) {
        Map<String, Object> body = Map.of("source_addr", senderId, "schedule_time", "", "encoding", 0, "message", message,
                "recipients", List.of(Map.of("recipient_id", 1, "dest_addr", phoneE164.replace("+", ""))));
        String auth = Base64.getEncoder().encodeToString((config.apiKey() + ":" + config.secretKey()).getBytes(StandardCharsets.UTF_8));
        try {
            String response = client.post().uri(config.url() == null ? "https://apisms.beem.africa/v1/send" : config.url())
                    .header("Authorization", "Basic " + auth).contentType(MediaType.APPLICATION_JSON)
                    .body(json.writeValueAsString(body)).retrieve().body(String.class);
            JsonNode node = json.readTree(response == null ? "{}" : response);
            if (node.path("successful").asBoolean(false)) {
                return SmsResult.ok(node.path("request_id").asString(null));
            }
            return SmsResult.failed("Beem: " + node.path("message").asString("rejected"));
        } catch (RestClientException e) {
            return SmsResult.failed("Beem: " + e.getMessage());
        }
    }
}
