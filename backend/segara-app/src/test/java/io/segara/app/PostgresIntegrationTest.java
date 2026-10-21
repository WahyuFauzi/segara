package io.segara.app;

import io.segara.app.web.dto.AccountResponse;
import io.segara.app.web.dto.BalanceResponse;
import io.segara.app.web.dto.LoginResponse;
import io.segara.app.web.dto.PaymentBatchResponse;
import io.segara.app.web.dto.PaymentResponse;
import io.segara.app.web.dto.ReconciliationResponse;
import io.segara.app.web.dto.StatementResponse;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Exercises the money, reconciliation and batch flows against a real
 * PostgreSQL instance, including the Flyway schema and Hibernate
 * {@code ddl-auto=validate}. The class is skipped automatically when no Docker
 * daemon is reachable, so a Docker-less {@code mvn verify} stays green; CI (and
 * OrbStack locally) executes it.
 */
@Tag("postgres")
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("postgres")
class PostgresIntegrationTest {

    private static final String STRONG_SECRET =
            "postgres-integration-secret-that-is-longer-than-32-bytes";
    private static final String TODAY = LocalDate.now(ZoneOffset.UTC).toString();

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("segara")
                    .withUsername("segara")
                    .withPassword("segara");

    @DynamicPropertySource
    static void postgresProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("segara.auth.secret", () -> STRONG_SECRET);
        registry.add("segara.auth.seed-enabled", () -> "false");
        registry.add("segara.outbox.enabled", () -> "false");
    }

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void appliesMigrationsAndSeedsTheDemoUsers() {
        Integer tenants = jdbc.queryForObject("select count(*) from tenants", Integer.class);
        Integer users = jdbc.queryForObject("select count(*) from users", Integer.class);

        assertEquals(1, tenants);
        assertEquals(3, users);
        assertTrue(jdbc.queryForObject(
                "select count(*) from information_schema.tables "
                        + "where table_schema = 'public' and table_name = 'payment_batches'",
                Integer.class) > 0);
    }

    @Test
    void runsTheMoneyReconciliationAndBatchFlowsOnPostgres() {
        String adminToken = login("admin", "admin123");
        String makerToken = login("maker", "maker123");
        String checkerToken = login("checker", "checker123");

        AccountResponse equity = openAccount(adminToken, "PG equity", "EQUITY");
        AccountResponse source = openAccount(adminToken, "PG operating", "ASSET");
        AccountResponse destination = openAccount(adminToken, "PG payroll", "ASSET");
        AccountResponse batchDestination = openAccount(adminToken, "PG supplier", "ASSET");

        postEntry(adminToken, "Opening balance", "OB-1", List.of(
                new Line(UUID.fromString(source.id()), new BigDecimal("1000.00")),
                new Line(UUID.fromString(equity.id()), new BigDecimal("-1000.00"))));

        PaymentResponse payment = initiatePayment(
                makerToken, "pg-payment-1", source, destination, "250.00");
        assertEquals("PENDING_APPROVAL", payment.status());
        assertEquals("APPROVED", approve(checkerToken, payment.id()).status());
        assertEquals("SETTLED", settle(checkerToken, payment.id()).status());

        assertEquals(0, new BigDecimal("750.00")
                .compareTo(balance(adminToken, source.id()).amount()));
        assertEquals(0, new BigDecimal("250.00")
                .compareTo(balance(adminToken, destination.id()).amount()));

        byte[] batchCsv = String.join("\n",
                        "destinationAccountId,amount,description",
                        batchDestination.id() + ",10.00,First supplier",
                        destination.id() + ",20.00,Second supplier",
                        "")
                .getBytes(StandardCharsets.UTF_8);
        PaymentBatchResponse batch = importBatch(makerToken, source.id(), batchCsv);
        assertEquals("PROCESSED", batch.status());
        assertEquals(2, batch.successCount());
        assertEquals(0, batch.failureCount());
        assertEquals(HttpStatus.OK, getBatch(adminToken, batch.id()).getStatusCode());

        byte[] statementCsv = String.join("\n",
                        "date,reference,amount,description",
                        TODAY + ",OB-1,1000.00,Opening balance",
                        TODAY + ",SIM-" + payment.id() + ",-250.00,Supplier payment",
                        "")
                .getBytes(StandardCharsets.UTF_8);
        StatementResponse statement = importStatement(makerToken, source.id(), statementCsv);
        assertEquals(2, statement.lines().size());
        assertEquals(0, new BigDecimal("750.00")
                .compareTo(statement.closingBalance()));

        ReconciliationResponse reconciliation = reconcile(checkerToken, statement.id());
        assertEquals(2, reconciliation.matchedCount());
        assertEquals(0, reconciliation.unmatchedStatementCount());
        assertEquals(0, reconciliation.unmatchedLedgerCount());
        assertEquals(0, reconciliation.breakCount());
        assertTrue(reconciliation.balanced());

        ReconciliationResponse fetched = getReconciliation(adminToken, reconciliation.id());
        assertEquals(0, fetched.breakCount());
        assertEquals(0, new BigDecimal("750.00")
                .compareTo(fetched.ledgerClosingBalance()));

        assertEquals(2, jdbc.queryForObject(
                "select count(*) from payment_batch_lines where batch_id = ?::uuid",
                Integer.class, batch.id()));
        assertTrue(jdbc.queryForObject("select count(*) from outbox", Integer.class) >= 6);
        assertEquals(1, jdbc.queryForObject(
                "select count(*) from payments where idempotency_key = ?",
                Integer.class, "pg-payment-1"));
    }

    private String login(String username, String password) {
        ResponseEntity<LoginResponse> response = restTemplate.postForEntity(
                "/v1/auth/login",
                new HttpEntity<>(new LoginRequest(username, password), baseJsonHeaders()),
                LoginResponse.class);
        assertEquals(HttpStatus.OK, response.getStatusCode(), String.valueOf(response.getBody()));
        assertNotNull(response.getBody());
        return response.getBody().token();
    }

    private AccountResponse openAccount(String token, String name, String type) {
        ResponseEntity<AccountResponse> response = restTemplate.exchange(
                "/v1/accounts",
                HttpMethod.POST,
                new HttpEntity<>(new OpenAccount(
                        name + " " + UUID.randomUUID(), type, "USD", 2), tokenHeaders(token)),
                AccountResponse.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode(),
                String.valueOf(response.getBody()));
        assertNotNull(response.getBody());
        return response.getBody();
    }

    private void postEntry(
            String token, String description, String reference, List<Line> lines) {
        ResponseEntity<String> response = restTemplate.exchange(
                "/v1/ledger/entries",
                HttpMethod.POST,
                new HttpEntity<>(new PostEntry(description, reference, lines), tokenHeaders(token)),
                String.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode(), response.getBody());
    }

    private PaymentResponse initiatePayment(
            String token,
            String key,
            AccountResponse source,
            AccountResponse destination,
            String amount) {
        HttpHeaders headers = tokenHeaders(token);
        headers.set("Idempotency-Key", key);
        ResponseEntity<PaymentResponse> response = restTemplate.exchange(
                "/v1/payments",
                HttpMethod.POST,
                new HttpEntity<>(new Initiate(
                        UUID.fromString(source.id()),
                        UUID.fromString(destination.id()),
                        new BigDecimal(amount),
                        "Postgres flow"), headers),
                PaymentResponse.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode(),
                String.valueOf(response.getBody()));
        assertNotNull(response.getBody());
        return response.getBody();
    }

    private PaymentResponse approve(String token, String paymentId) {
        ResponseEntity<PaymentResponse> response = restTemplate.exchange(
                "/v1/payments/{id}/approve",
                HttpMethod.POST,
                new HttpEntity<>(tokenHeaders(token)),
                PaymentResponse.class,
                paymentId);
        assertEquals(HttpStatus.OK, response.getStatusCode(), String.valueOf(response.getBody()));
        return response.getBody();
    }

    private PaymentResponse settle(String token, String paymentId) {
        ResponseEntity<PaymentResponse> response = restTemplate.exchange(
                "/v1/payments/{id}/settle",
                HttpMethod.POST,
                new HttpEntity<>(tokenHeaders(token)),
                PaymentResponse.class,
                paymentId);
        assertEquals(HttpStatus.OK, response.getStatusCode(), String.valueOf(response.getBody()));
        return response.getBody();
    }

    private BalanceResponse balance(String token, String accountId) {
        ResponseEntity<BalanceResponse> response = restTemplate.exchange(
                "/v1/accounts/{id}/balance",
                HttpMethod.GET,
                new HttpEntity<>(tokenHeaders(token)),
                BalanceResponse.class,
                accountId);
        assertEquals(HttpStatus.OK, response.getStatusCode(), String.valueOf(response.getBody()));
        assertNotNull(response.getBody());
        return response.getBody();
    }

    private PaymentBatchResponse importBatch(String token, String sourceAccountId, byte[] csv) {
        ResponseEntity<PaymentBatchResponse> response = restTemplate.exchange(
                "/v1/payment-batches/import?sourceAccountId=" + sourceAccountId,
                HttpMethod.POST,
                multipart(csv, "payments.csv", token),
                PaymentBatchResponse.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode(),
                String.valueOf(response.getBody()));
        assertNotNull(response.getBody());
        return response.getBody();
    }

    private ResponseEntity<PaymentBatchResponse> getBatch(String token, String batchId) {
        return restTemplate.exchange(
                "/v1/payment-batches/{id}",
                HttpMethod.GET,
                new HttpEntity<>(tokenHeaders(token)),
                PaymentBatchResponse.class,
                batchId);
    }

    private StatementResponse importStatement(
            String token, String accountId, byte[] csv) {
        ResponseEntity<StatementResponse> response = restTemplate.exchange(
                "/v1/statements/import?accountId=" + accountId,
                HttpMethod.POST,
                multipart(csv, "statement.csv", token),
                StatementResponse.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode(),
                String.valueOf(response.getBody()));
        assertNotNull(response.getBody());
        return response.getBody();
    }

    private ReconciliationResponse reconcile(String token, String statementId) {
        ResponseEntity<ReconciliationResponse> response = restTemplate.exchange(
                "/v1/reconciliations",
                HttpMethod.POST,
                new HttpEntity<>(
                        new RunReconciliation(UUID.fromString(statementId)), tokenHeaders(token)),
                ReconciliationResponse.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode(),
                String.valueOf(response.getBody()));
        assertNotNull(response.getBody());
        return response.getBody();
    }

    private ReconciliationResponse getReconciliation(String token, String id) {
        ResponseEntity<ReconciliationResponse> response = restTemplate.exchange(
                "/v1/reconciliations/{id}",
                HttpMethod.GET,
                new HttpEntity<>(tokenHeaders(token)),
                ReconciliationResponse.class,
                id);
        assertEquals(HttpStatus.OK, response.getStatusCode(), String.valueOf(response.getBody()));
        assertNotNull(response.getBody());
        return response.getBody();
    }

    private HttpEntity<MultiValueMap<String, Object>> multipart(
            byte[] content, String fileName, String token) {
        ByteArrayResource file = new ByteArrayResource(content) {
            @Override
            public String getFilename() {
                return fileName;
            }
        };
        MultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
        parts.add("file", file);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        headers.setBearerAuth(token);
        return new HttpEntity<>(parts, headers);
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

    record LoginRequest(String username, String password) {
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

    record RunReconciliation(UUID statementId) {
    }
}
