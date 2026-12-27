package com.schoolmanagement.communications.infrastructure.adapter;

import com.schoolmanagement.communications.application.CommunicationsProperties;
import com.schoolmanagement.communications.application.port.SmsProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;

/** The SMS provider chosen by {@code app.communications.sms.provider} (console, beem, africastalking). */
@Configuration(proxyBeanMethods = false)
class SmsProviderConfig {

    @Bean
    SmsProvider smsProvider(CommunicationsProperties properties, JsonMapper json) {
        CommunicationsProperties.Sms sms = properties.sms();
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(20));
        RestClient client = RestClient.builder().requestFactory(factory).build();
        return switch (sms.provider()) {
            case "beem" -> new BeemSmsProvider(sms.beem(), sms.senderId(), client, json);
            case "africastalking" -> new AfricasTalkingSmsProvider(sms.africastalking(), sms.senderId(), client, json);
            case "console" -> new ConsoleSmsProvider(sms.logContent());
            default -> throw new IllegalStateException("Unknown SMS_PROVIDER: " + sms.provider());
        };
    }
}
