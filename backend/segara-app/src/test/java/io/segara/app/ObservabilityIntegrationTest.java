package io.segara.app;

import io.segara.app.web.dto.AccountResponse;
import io.segara.app.web.dto.LoginResponse;
import io.segara.app.web.dto.PaymentResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureObservability
@ActiveProfiles("h2")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ObservabilityIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private Environment environment;

    private String adminToken;
    private String makerToken;
    private String checkerToken;

    @BeforeEach
    void authenticate() {
        adminToken = login("admin", "admin123");
        makerToken = login("maker", "maker123");
        checkerToken = login("checker", "checker123");
    }

    @Test
    void responsesCarryRequestIdAndSecurityHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Request-Id", "test-request-id-123");

        ResponseEntity<String> response = restTemplate.exchange(
                "/v1/health", HttpMethod.GET, new HttpEntity<>(headers), String.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("test-request-id-123",
                response.getHeaders().getFirst("X-Request-Id"));
        assertEquals("nosniff",
                response.getHeaders().getFirst("X-Content-Type-Options"));
        assertEquals("SAMEORIGIN",
                response.getHeaders().getFirst("X-Frame-Options"));
        assertEquals("no-referrer",
                response.getHeaders().getFirst("Referrer-Policy"));

        ResponseEntity<String> generated = restTemplate.getForEntity(
                "/v1/health", String.class);
        String generatedId = generated.getHeaders().getFirst("X-Request-Id");
        assertNotNull(generatedId);
        assertFalse(generatedId.isBlank());
        assertFalse(generatedId.contains("test-request-id-123"));
    }

    @Test
    void authResponsesAreNotCacheable() {
        ResponseEntity<LoginResponse> response = restTemplate.postForEntity(
                "/v1/auth/login",
                new HttpEntity<>(new Login("admin", "admin123"), baseJsonHeaders()),
                LoginResponse.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        String cacheControl = response.getHeaders().getFirst("Cache-Control");
        assertNotNull(cacheControl);
        assertTrue(cacheControl.contains("no-store"), cacheControl);
        assertNotNull(response.getHeaders().getFirst("X-Request-Id"));
    }

    @Test
    void customMetricsAreExposedOnThePrometheusEndpoint() {
        AccountResponse funding = openAccount("Observability equity", "EQUITY");
        AccountResponse source = openAccount("Observability cash", "ASSET");
        AccountResponse destination = openAccount("Observability payroll", "ASSET");

        postEntry("Observability funding", List.of(
                new Line(UUID.fromString(source.id()), new BigDecimal("500.00")),
                new Line(UUID.fromString(funding.id()), new BigDecimal("-500.00"))));

        PaymentResponse payment = initiate("obs-key-1", source, destination, "25.00");
        approve(payment.id());
        settle(payment.id());

        // A failed login exercises the failure outcome tag.
        restTemplate.postForEntity(
                "/v1/auth/login",
                new HttpEntity<>(new Login("admin", "wrong-password"), baseJsonHeaders()),
                String.class);

        ResponseEntity<String> prometheus = restTemplate.getForEntity(
                "/actuator/prometheus", String.class);
        assertEquals(HttpStatus.OK, prometheus.getStatusCode());
        String metrics = prometheus.getBody();
        assertNotNull(metrics);

        assertTrue(metrics.contains("segara_auth_logins_total"), "auth counter");
        assertTrue(metrics.contains("outcome=\"success\""), "success outcome");
        assertTrue(metrics.contains("outcome=\"failure\""), "failure outcome");
        assertTrue(metrics.contains("segara_payments_total"), "payments counter");
        assertTrue(metrics.contains("action=\"initiated\""), "initiated action");
        assertTrue(metrics.contains("action=\"approved\""), "approved action");
        assertTrue(metrics.contains("action=\"settled\""), "settled action");
        assertTrue(metrics.contains("segara_payments_settled_total"), "settled total");
        assertTrue(metrics.contains("segara_journal_posts_total"), "journal counter");
        assertTrue(metrics.contains("segara_payments_initiate_duration_seconds_count"),
                "initiate timer");
        assertTrue(metrics.contains("segara_journal_post_duration_seconds_count"),
                "journal timer");
        assertTrue(metrics.contains("asset=\"USD\""), "asset tag");
    }

    @Test
    void tracingIsOptInAndDisabledByDefault() {
        assertEquals("false", environment.getProperty("management.tracing.enabled"));
    }

    private AccountResponse openAccount(String name, String type) {
        ResponseEntity<AccountResponse> response = restTemplate.exchange(
                "/v1/accounts",
                HttpMethod.POST,
                new HttpEntity<>(
                        new OpenAccount(name, type, "USD", 2), tokenHeaders(adminToken)),
                AccountResponse.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode(),
                String.valueOf(response.getBody()));
        return response.getBody();
    }

    private void postEntry(String description, List<Line> lines) {
        ResponseEntity<String> response = restTemplate.exchange(
                "/v1/ledger/entries",
                HttpMethod.POST,
                new HttpEntity<>(
                        new PostEntry(description, "OBS-1", lines), tokenHeaders(adminToken)),
                String.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode(), response.getBody());
    }

    private PaymentResponse initiate(
            String key, AccountResponse source, AccountResponse destination, String amount) {
        ResponseEntity<PaymentResponse> response = restTemplate.exchange(
                "/v1/payments",
                HttpMethod.POST,
                new HttpEntity<>(
                        new Initiate(
                                UUID.fromString(source.id()),
                                UUID.fromString(destination.id()),
                                new BigDecimal(amount),
                                "Observability"),
                        idempotencyHeaders(key, makerToken)),
                PaymentResponse.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode(),
                String.valueOf(response.getBody()));
        return response.getBody();
    }

    private void approve(String paymentId) {
        ResponseEntity<PaymentResponse> response = restTemplate.exchange(
                "/v1/payments/{id}/approve",
                HttpMethod.POST,
                new HttpEntity<>(tokenHeaders(checkerToken)),
                PaymentResponse.class,
                paymentId);
        assertEquals(HttpStatus.OK, response.getStatusCode());
    }

    private void settle(String paymentId) {
        ResponseEntity<PaymentResponse> response = restTemplate.exchange(
                "/v1/payments/{id}/settle",
                HttpMethod.POST,
                new HttpEntity<>(tokenHeaders(checkerToken)),
                PaymentResponse.class,
                paymentId);
        assertEquals(HttpStatus.OK, response.getStatusCode());
    }

    private String login(String username, String password) {
        ResponseEntity<LoginResponse> response = restTemplate.postForEntity(
                "/v1/auth/login",
                new HttpEntity<>(new Login(username, password), baseJsonHeaders()),
                LoginResponse.class);
        assertEquals(HttpStatus.OK, response.getStatusCode(), String.valueOf(response.getBody()));
        return response.getBody().token();
    }

    private HttpHeaders baseJsonHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    private HttpHeaders tokenHeaders(String token) {
        HttpHeaders headers = baseJsonHeaders();
        headers.setBearerAuth(token);
        return headers;
    }

    private HttpHeaders idempotencyHeaders(String key, String token) {
        HttpHeaders headers = tokenHeaders(token);
        headers.set("Idempotency-Key", key);
        return headers;
    }

    record Login(String username, String password) {
    }

    record OpenAccount(String name, String type, String assetCode, int assetScale) {
    }

    record Line(UUID accountId, BigDecimal amount) {
    }

    record PostEntry(String description, String reference, List<Line> lines) {
    }

    record Initiate(
            UUID sourceAccountId,
            UUID destinationAccountId,
            BigDecimal amount,
            String reference) {
    }
}
