package io.segara.app;

import io.segara.app.persistence.repository.OutboxJpaRepository;
import io.segara.app.web.dto.AccountResponse;
import io.segara.app.web.dto.BalanceResponse;
import io.segara.app.web.dto.JournalEntryResponse;
import io.segara.app.web.dto.LoginResponse;
import io.segara.app.web.dto.PaymentResponse;
import io.segara.app.web.error.ApiError;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("h2")
class TreasuryIntegrationTest {

    private static final String ADMIN = "admin";
    private static final String MAKER = "maker";
    private static final String CHECKER = "checker";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private OutboxJpaRepository outboxRepository;

    @Autowired
    private com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    private String adminToken;
    private String makerToken;
    private String checkerToken;

    @BeforeEach
    void authenticate() {
        adminToken = login(ADMIN, "admin123");
        makerToken = login(MAKER, "maker123");
        checkerToken = login(CHECKER, "checker123");
    }

    @Test
    void runsTheCoreTreasuryFlowEndToEnd() {
        assertHealthy();

        AccountResponse funding = openAccount("Opening equity", "EQUITY");
        AccountResponse source = openAccount("Operating cash", "ASSET");
        AccountResponse destination = openAccount("Payroll cash", "ASSET");

        JournalEntryResponse fundingEntry = postEntry(
                "Opening balance",
                "OB-1",
                List.of(
                        new Line(UUID.fromString(source.id()), new BigDecimal("1000.00")),
                        new Line(UUID.fromString(funding.id()), new BigDecimal("-1000.00"))));
        assertEquals(2, fundingEntry.lines().size());

        ResponseEntity<JournalEntryResponse> fetchedEntry = get(
                "/v1/ledger/entries/{id}", JournalEntryResponse.class, fundingEntry.id());
        assertEquals(HttpStatus.OK, fetchedEntry.getStatusCode());
        assertEquals(2, fetchedEntry.getBody().lines().size());

        BalanceResponse funded = balance(source.id());
        assertEquals(0, new BigDecimal("1000.00").compareTo(funded.amount()));

        PaymentResponse created = initiatePayment(
                "idem-key-1", source, destination, "100.00");
        assertEquals("PENDING_APPROVAL", created.status());

        PaymentResponse replay = initiatePayment(
                "idem-key-1", source, destination, "100.00");
        assertEquals(created.id(), replay.id());

        ResponseEntity<ApiError> conflict = initiatePaymentExpectingConflict(
                "idem-key-1", source, destination, "101.00");
        assertEquals(HttpStatus.CONFLICT, conflict.getStatusCode());
        assertNotNull(conflict.getBody());

        ResponseEntity<String> makerApproval = approveRaw(created.id());
        assertEquals(HttpStatus.FORBIDDEN, makerApproval.getStatusCode());

        ResponseEntity<PaymentResponse> approved = approve(
                created.id(), PaymentResponse.class);
        assertEquals(HttpStatus.OK, approved.getStatusCode());
        assertEquals("APPROVED", approved.getBody().status());

        ResponseEntity<PaymentResponse> settled = settle(created.id());
        assertEquals(HttpStatus.OK, settled.getStatusCode());
        assertEquals("SETTLED", settled.getBody().status());

        ResponseEntity<PaymentResponse> fetchedPayment = get(
                "/v1/payments/{id}", PaymentResponse.class, created.id());
        assertEquals(HttpStatus.OK, fetchedPayment.getStatusCode());
        assertEquals("SETTLED", fetchedPayment.getBody().status());

        assertEquals(0, new BigDecimal("900.00").compareTo(balance(source.id()).amount()));
        assertEquals(0, new BigDecimal("100.00").compareTo(balance(destination.id()).amount()));

        List<JournalEntryResponse> sourceEntries = entries(source.id());
        assertEquals(2, sourceEntries.size());

        assertEquals(3, outboxRepository.findAll().size());
        assertTrue(outboxRepository.findAll().stream()
                .allMatch(event -> event.getPublishedAt() == null));

        ResponseEntity<ApiError> unbalanced = postEntryExpectingError(
                "Broken entry",
                List.of(
                        new Line(UUID.fromString(source.id()), new BigDecimal("10.00")),
                        new Line(UUID.fromString(funding.id()), new BigDecimal("-9.00"))));
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, unbalanced.getStatusCode());
    }

    private void assertHealthy() {
        ResponseEntity<String> health =
                restTemplate.getForEntity("/v1/health", String.class);
        assertEquals(HttpStatus.OK, health.getStatusCode());
        assertTrue(health.getBody().contains("\"status\":\"UP\""));

        ResponseEntity<String> apiDocs =
                restTemplate.getForEntity("/v3/api-docs", String.class);
        assertEquals(HttpStatus.OK, apiDocs.getStatusCode());
        assertTrue(apiDocs.getBody().contains("Segara Treasury API"));
    }

    private AccountResponse openAccount(String name, String type) {
        ResponseEntity<AccountResponse> response = restTemplate.postForEntity(
                "/v1/accounts",
                new HttpEntity<>(new OpenAccount(name, type, "USD", 2), jsonHeaders()),
                AccountResponse.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        return response.getBody();
    }

    private JournalEntryResponse postEntry(
            String description, String reference, List<Line> lines) {
        ResponseEntity<JournalEntryResponse> response = restTemplate.postForEntity(
                "/v1/ledger/entries",
                new HttpEntity<>(new PostEntry(description, reference, lines), jsonHeaders()),
                JournalEntryResponse.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        return response.getBody();
    }

    private ResponseEntity<ApiError> postEntryExpectingError(
            String description, List<Line> lines) {
        return restTemplate.exchange(
                "/v1/ledger/entries",
                HttpMethod.POST,
                new HttpEntity<>(new PostEntry(description, null, lines), jsonHeaders()),
                ApiError.class);
    }

    private BalanceResponse balance(String accountId) {
        ResponseEntity<BalanceResponse> response = get(
                "/v1/accounts/{id}/balance", BalanceResponse.class, accountId);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        return response.getBody();
    }

    private List<JournalEntryResponse> entries(String accountId) {
        ResponseEntity<String> response = get(
                "/v1/accounts/{id}/entries", String.class, accountId);
        assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
        try {
            return List.of(objectMapper.readValue(
                    response.getBody(), JournalEntryResponse[].class));
        } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
            throw new IllegalStateException("could not parse entries response", ex);
        }
    }

    private <T> ResponseEntity<T> get(String url, Class<T> type, Object... uriVariables) {
        return restTemplate.exchange(
                url,
                HttpMethod.GET,
                new HttpEntity<>(tokenHeaders(adminToken)),
                type,
                uriVariables);
    }

    private String login(String username, String password) {
        ResponseEntity<LoginResponse> response = restTemplate.postForEntity(
                "/v1/auth/login",
                new HttpEntity<>(new Login(username, password), baseJsonHeaders()),
                LoginResponse.class);
        assertEquals(HttpStatus.OK, response.getStatusCode(), String.valueOf(response.getBody()));
        assertNotNull(response.getBody());
        return response.getBody().token();
    }

    private PaymentResponse initiatePayment(
            String key,
            AccountResponse source,
            AccountResponse destination,
            String amount) {
        ResponseEntity<PaymentResponse> response = restTemplate.exchange(
                "/v1/payments",
                HttpMethod.POST,
                new HttpEntity<>(
                        new Initiate(
                                UUID.fromString(source.id()),
                                UUID.fromString(destination.id()),
                                new BigDecimal(amount),
                                "Invoice 42"),
                        idempotencyHeaders(key, makerToken)),
                PaymentResponse.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        return response.getBody();
    }

    private ResponseEntity<ApiError> initiatePaymentExpectingConflict(
            String key,
            AccountResponse source,
            AccountResponse destination,
            String amount) {
        return restTemplate.exchange(
                "/v1/payments",
                HttpMethod.POST,
                new HttpEntity<>(
                        new Initiate(
                                UUID.fromString(source.id()),
                                UUID.fromString(destination.id()),
                                new BigDecimal(amount),
                                "Invoice 42"),
                        idempotencyHeaders(key, makerToken)),
                ApiError.class);
    }

    private <T> ResponseEntity<T> approve(String paymentId, Class<T> responseType) {
        return restTemplate.exchange(
                "/v1/payments/{id}/approve",
                HttpMethod.POST,
                new HttpEntity<>(tokenHeaders(checkerToken)),
                responseType,
                paymentId);
    }

    private ResponseEntity<String> approveRaw(String paymentId) {
        return restTemplate.exchange(
                "/v1/payments/{id}/approve",
                HttpMethod.POST,
                new HttpEntity<>(tokenHeaders(makerToken)),
                String.class,
                paymentId);
    }

    private ResponseEntity<PaymentResponse> settle(String paymentId) {
        return restTemplate.exchange(
                "/v1/payments/{id}/settle",
                HttpMethod.POST,
                new HttpEntity<>(tokenHeaders(checkerToken)),
                PaymentResponse.class,
                paymentId);
    }

    private HttpHeaders jsonHeaders() {
        return tokenHeaders(adminToken);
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
