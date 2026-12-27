package com.schoolmanagement.communications.infrastructure.adapter;

import com.schoolmanagement.communications.application.CommunicationsProperties;
import com.schoolmanagement.communications.application.port.SmsProvider;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Africa's Talking SMS (form POST to /version1/messaging with the apiKey header). */
class AfricasTalkingSmsProvider implements SmsProvider {

    private final CommunicationsProperties.AfricasTalking config;
    private final String senderId;
    private final RestClient client;
    private final JsonMapper json;

    AfricasTalkingSmsProvider(CommunicationsProperties.AfricasTalking config, String senderId, RestClient client, JsonMapper json) {
        if (config.username() == null || config.username().isBlank() || config.apiKey() == null || config.apiKey().isBlank()) {
            throw new IllegalStateException("SMS_PROVIDER=africastalking needs AFRICASTALKING_USERNAME and AFRICASTALKING_API_KEY");
        }
        this.config = config;
        this.senderId = senderId;
        this.client = client;
        this.json = json;
    }

    @Override
    public String name() {
        return "africastalking";
    }

    @Override
    public SmsResult send(String phoneE164, String message) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("username", config.username());
        form.add("to", phoneE164);
        form.add("message", message);
        if (senderId != null && !senderId.isBlank()) {
            form.add("from", senderId);
        }
        try {
            String response = client.post()
                    .uri(config.url() == null ? "https://api.africastalking.com/version1/messaging" : config.url())
                    .header("apiKey", config.apiKey()).accept(MediaType.APPLICATION_JSON)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(String.class);
            JsonNode recipient = json.readTree(response == null ? "{}" : response).path("SMSMessageData").path("Recipients").path(0);
            if ("Success".equalsIgnoreCase(recipient.path("status").asString(""))) {
                return SmsResult.ok(recipient.path("messageId").asString(null));
            }
            return SmsResult.failed("Africa's Talking: " + recipient.path("status").asString("rejected"));
        } catch (RestClientException e) {
            return SmsResult.failed("Africa's Talking: " + e.getMessage());
        }
    }
}
