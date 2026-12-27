package com.schoolmanagement.shared.security;

import com.schoolmanagement.shared.security.jwt.JwtTokenService;
import com.schoolmanagement.support.IntegrationTest;
import com.schoolmanagement.support.TestTokens;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Request limits (per account, per anonymous client, per webhook caller) and the Prometheus endpoint's own credentials.
 * Each scenario uses its own client address (X-Forwarded-For, trusted from nginx), so counters never mix. Each sends
 * more than twice the limit, so a minute boundary in the middle of a scenario cannot hide the limit.
 */
@IntegrationTest
@TestPropertySource(properties = {
        "app.rate-limit.user-per-minute=5",
        "app.rate-limit.anonymous-per-minute=3",
        "app.rate-limit.webhook-per-minute=3",
        "app.rate-limit.client-per-minute=1000",
        "app.metrics.username=prometheus",
        "app.metrics.password=scrape-only-0123456789"
})
class EdgeProtectionIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JwtTokenService jwt;

    private static String randomIp() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        return "10." + r.nextInt(1, 255) + "." + r.nextInt(1, 255) + "." + r.nextInt(1, 255);
    }

    private List<MockHttpServletResponse> send(int times, java.util.function.Supplier<MockHttpServletRequestBuilder> request) throws Exception {
        List<MockHttpServletResponse> responses = new ArrayList<>();
        for (int i = 0; i < times; i++) {
            responses.add(mvc.perform(request.get()).andReturn().getResponse());
        }
        return responses;
    }

    private static List<Integer> statuses(List<MockHttpServletResponse> responses) {
        return responses.stream().map(MockHttpServletResponse::getStatus).toList();
    }

    @Test
    void anonymousCallersAreLimitedPerClientAddress() throws Exception {
        String ip = randomIp();
        List<MockHttpServletResponse> responses = send(8, () -> get("/api/v1/students").header("X-Forwarded-For", ip));
        assertThat(responses.getFirst().getStatus()).isEqualTo(401);
        MockHttpServletResponse limited = responses.stream().filter(r -> r.getStatus() == 429).findFirst().orElseThrow();
        assertThat(limited.getHeader(HttpHeaders.RETRY_AFTER)).isNotBlank();
        assertThat(limited.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        // another client is not affected
        assertThat(mvc.perform(get("/api/v1/students").header("X-Forwarded-For", randomIp())).andReturn().getResponse().getStatus())
                .isEqualTo(401);
    }

    @Test
    void signedInUsersAreLimitedPerAccountNotPerAddress() throws Exception {
        String ip = randomIp();
        String first = TestTokens.bearer(jwt, UUID.randomUUID(), "STUDENT_VIEW");
        String second = TestTokens.bearer(jwt, UUID.randomUUID(), "STUDENT_VIEW");
        List<Integer> statuses = statuses(send(12, () -> get("/api/v1/core/school").header("X-Forwarded-For", ip)
                .header(HttpHeaders.AUTHORIZATION, first)));
        assertThat(statuses.subList(0, 5)).doesNotContain(429);
        assertThat(statuses).contains(429);
        assertThat(mvc.perform(get("/api/v1/core/school").header("X-Forwarded-For", ip).header(HttpHeaders.AUTHORIZATION, second))
                .andReturn().getResponse().getStatus()).isNotEqualTo(429);
    }

    @Test
    void paymentCallbacksHaveTheirOwnAllowance() throws Exception {
        String ip = randomIp();
        List<Integer> statuses = statuses(send(8, () -> post("/api/v1/payments/webhooks/aggregator")
                .header("X-Forwarded-For", ip).contentType(MediaType.APPLICATION_JSON).content("{}")));
        assertThat(statuses.getFirst()).isNotEqualTo(429);
        assertThat(statuses).contains(429);
    }

    @Test
    void healthProbesAreNeverLimited() throws Exception {
        String ip = randomIp();
        assertThat(statuses(send(10, () -> get("/actuator/health/liveness").header("X-Forwarded-For", ip)))).containsOnly(200);
    }

    @Test
    void prometheusNeedsItsOwnCredentials() throws Exception {
        String good = "Basic " + Base64.getEncoder().encodeToString("prometheus:scrape-only-0123456789".getBytes(StandardCharsets.UTF_8));
        String bad = "Basic " + Base64.getEncoder().encodeToString("prometheus:guess".getBytes(StandardCharsets.UTF_8));
        assertThat(mvc.perform(get("/actuator/prometheus")).andReturn().getResponse().getStatus()).isEqualTo(401);
        assertThat(mvc.perform(get("/actuator/prometheus").header(HttpHeaders.AUTHORIZATION, bad)).andReturn().getResponse().getStatus())
                .isEqualTo(401);
        assertThat(mvc.perform(get("/actuator/prometheus").header(HttpHeaders.AUTHORIZATION,
                TestTokens.superAdminBearer(jwt))).andReturn().getResponse().getStatus()).isEqualTo(401);
        MockHttpServletResponse scrape = mvc.perform(get("/actuator/prometheus").header(HttpHeaders.AUTHORIZATION, good))
                .andReturn().getResponse();
        assertThat(scrape.getStatus()).isEqualTo(200);
        assertThat(scrape.getContentAsString()).contains("jvm_memory_used_bytes");
    }
}
