package io.segara.app;

import io.segara.app.web.dto.AccountResponse;
import io.segara.app.web.dto.BalanceResponse;
import io.segara.app.web.dto.JournalEntryResponse;
import io.segara.app.web.dto.LoginResponse;
import io.segara.app.web.dto.PaymentBatchResponse;
import io.segara.app.web.dto.PaymentResponse;
import io.segara.app.web.dto.ReconciliationResponse;
import io.segara.app.web.dto.StatementResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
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
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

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
 * The composed treasury journey: a bulk CSV import creates payments, those
 * payments are approved and settled through the normal maker-checker flow, and
 * the resulting ledger postings reconcile against the imported bank statement
 * with zero breaks.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("h2")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class TreasuryJourneyIntegrationTest {

    private static final String TODAY = LocalDate.now(ZoneOffset.UTC).toString();

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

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
    void bulkImportApproveSettleImportStatementReconcileWithZeroBreaks() {
        AccountResponse source = openAccount("Journey operating", "ASSET");
        AccountResponse firstDestination = openAccount("Journey supplier one", "ASSET");
        AccountResponse secondDestination = openAccount("Journey supplier two", "ASSET");
        AccountResponse equity = openAccount("Journey equity", "EQUITY");

        postEntry("Opening balance", "OB-1", List.of(
                new Line(UUID.fromString(source.id()), new BigDecimal("1000.00")),
                new Line(UUID.fromString(equity.id()), new BigDecimal("-1000.00"))));

        byte[] csv = csv(
                "destinationAccountId,amount,description",
                firstDestination.id() + ",100.00,Supplier one",
                secondDestination.id() + ",50.00,Supplier two");
        PaymentBatchResponse batch = importBatch(source.id(), csv);
        assertEquals("PROCESSED", batch.status());
        assertEquals(2, batch.successCount());
        assertEquals(0, batch.failureCount());
        assertTrue(batch.lines().stream().allMatch(line -> line.paymentId() != null));

        List<String> paymentIds = batch.lines().stream()
                .map(PaymentBatchResponse.PaymentBatchLineResponse::paymentId)
                .toList();
        for (String paymentId : paymentIds) {
            PaymentResponse approved = approve(paymentId);
            assertEquals("APPROVED", approved.status());
            PaymentResponse settled = settle(paymentId);
            assertEquals("SETTLED", settled.status());
        }

        assertEquals(0, new BigDecimal("850.00")
                .compareTo(balance(source.id()).amount()));
        assertEquals(0, new BigDecimal("100.00")
                .compareTo(balance(firstDestination.id()).amount()));
        assertEquals(0, new BigDecimal("50.00")
                .compareTo(balance(secondDestination.id()).amount()));

        byte[] statementCsv = csv(
                "date,reference,amount,description",
                TODAY + ",OB-1,1000.00,Opening balance",
                TODAY + ",SIM-" + paymentIds.get(0) + ",-100.00,Supplier one",
                TODAY + ",SIM-" + paymentIds.get(1) + ",-50.00,Supplier two");
        StatementResponse statement = importStatement(source.id(), statementCsv);
        assertEquals(3, statement.lines().size());
        assertEquals(0, new BigDecimal("850.00")
                .compareTo(statement.closingBalance()));

        ReconciliationResponse reconciliation = reconcile(statement.id());
        assertEquals(3, reconciliation.matchedCount());
        assertEquals(0, reconciliation.unmatchedStatementCount());
        assertEquals(0, reconciliation.unmatchedLedgerCount());
        assertEquals(0, reconciliation.breakCount());
        assertTrue(reconciliation.balanced());
        assertEquals(0, new BigDecimal("850.00")
                .compareTo(reconciliation.ledgerClosingBalance()));
        assertEquals(0, new BigDecimal("850.00")
                .compareTo(reconciliation.statementClosingBalance()));
        assertTrue(reconciliation.breaks().isEmpty());
        assertTrue(reconciliation.unmatchedStatement().isEmpty());
        assertTrue(reconciliation.unmatchedLedger().isEmpty());

        ReconciliationResponse reloaded = get(
                "/v1/reconciliations/{id}", ReconciliationResponse.class, reconciliation.id());
        assertEquals(0, reloaded.breakCount());

        assertEquals(3, entries(source.id()).size());

        // The file content is the batch identity: a retry cannot double-pay.
        PaymentBatchResponse reimported = importBatch(source.id(), csv);
        assertEquals(batch.id(), reimported.id());
        assertEquals(paymentIds, reimported.lines().stream()
                .map(PaymentBatchResponse.PaymentBatchLineResponse::paymentId)
                .toList());
        assertEquals(3, entries(source.id()).size());
    }

    private AccountResponse openAccount(String name, String type) {
        ResponseEntity<AccountResponse> response = restTemplate.exchange(
                "/v1/accounts",
                HttpMethod.POST,
                new HttpEntity<>(
                        new OpenAccount(name + " " + UUID.randomUUID(), type, "USD", 2),
                        adminHeaders()),
                AccountResponse.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode(),
                String.valueOf(response.getBody()));
        assertNotNull(response.getBody());
        return response.getBody();
    }

    private void postEntry(String description, String reference, List<Line> lines) {
        ResponseEntity<String> response = restTemplate.exchange(
                "/v1/ledger/entries",
                HttpMethod.POST,
                new HttpEntity<>(new PostEntry(description, reference, lines), adminHeaders()),
                String.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode(), response.getBody());
    }

    private BalanceResponse balance(String accountId) {
        ResponseEntity<BalanceResponse> response = restTemplate.exchange(
                "/v1/accounts/{id}/balance",
                HttpMethod.GET,
                new HttpEntity<>(adminHeaders()),
                BalanceResponse.class,
                accountId);
        assertEquals(HttpStatus.OK, response.getStatusCode(),
                String.valueOf(response.getBody()));
        assertNotNull(response.getBody());
        return response.getBody();
    }

    private PaymentBatchResponse importBatch(String sourceAccountId, byte[] content) {
        ResponseEntity<PaymentBatchResponse> response = restTemplate.exchange(
                "/v1/payment-batches/import?sourceAccountId=" + sourceAccountId,
                HttpMethod.POST,
                multipart(content, "payments.csv", makerToken),
                PaymentBatchResponse.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode(),
                String.valueOf(response.getBody()));
        assertNotNull(response.getBody());
        return response.getBody();
    }

    private PaymentResponse approve(String paymentId) {
        ResponseEntity<PaymentResponse> response = restTemplate.exchange(
                "/v1/payments/{id}/approve",
                HttpMethod.POST,
                new HttpEntity<>(tokenHeaders(checkerToken)),
                PaymentResponse.class,
                paymentId);
        assertEquals(HttpStatus.OK, response.getStatusCode(), String.valueOf(response.getBody()));
        assertNotNull(response.getBody());
        return response.getBody();
    }

    private PaymentResponse settle(String paymentId) {
        ResponseEntity<PaymentResponse> response = restTemplate.exchange(
                "/v1/payments/{id}/settle",
                HttpMethod.POST,
                new HttpEntity<>(tokenHeaders(checkerToken)),
                PaymentResponse.class,
                paymentId);
        assertEquals(HttpStatus.OK, response.getStatusCode(), String.valueOf(response.getBody()));
        assertNotNull(response.getBody());
        return response.getBody();
    }

    private StatementResponse importStatement(String accountId, byte[] content) {
        ResponseEntity<StatementResponse> response = restTemplate.exchange(
                "/v1/statements/import?accountId=" + accountId,
                HttpMethod.POST,
                multipart(content, "statement.csv", makerToken),
                StatementResponse.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode(),
                String.valueOf(response.getBody()));
        assertNotNull(response.getBody());
        return response.getBody();
    }

    private ReconciliationResponse reconcile(String statementId) {
        ResponseEntity<ReconciliationResponse> response = restTemplate.exchange(
                "/v1/reconciliations",
                HttpMethod.POST,
                new HttpEntity<>(
                        new RunReconciliation(UUID.fromString(statementId)),
                        tokenHeaders(checkerToken)),
                ReconciliationResponse.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode(),
                String.valueOf(response.getBody()));
        assertNotNull(response.getBody());
        return response.getBody();
    }

    private List<JournalEntryResponse> entries(String accountId) {
        ResponseEntity<String> response = restTemplate.exchange(
                "/v1/accounts/{id}/entries",
                HttpMethod.GET,
                new HttpEntity<>(adminHeaders()),
                String.class,
                accountId);
        assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
        try {
            return List.of(objectMapper.readValue(
                    response.getBody(), JournalEntryResponse[].class));
        } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
            throw new IllegalStateException("could not parse entries response", ex);
        }
    }

    private <T> T get(String url, Class<T> type, Object... uriVariables) {
        ResponseEntity<T> response = restTemplate.exchange(
                url, HttpMethod.GET, new HttpEntity<>(adminHeaders()), type, uriVariables);
        assertEquals(HttpStatus.OK, response.getStatusCode(), String.valueOf(response.getBody()));
        assertNotNull(response.getBody());
        return response.getBody();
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

    private static byte[] csv(String... lines) {
        return (String.join("\n", lines) + "\n").getBytes(StandardCharsets.UTF_8);
    }

    private HttpHeaders adminHeaders() {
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

    record LoginRequest(String username, String password) {
    }

    record OpenAccount(String name, String type, String assetCode, int assetScale) {
    }

    record Line(UUID accountId, BigDecimal amount) {
    }

    record PostEntry(String description, String reference, List<Line> lines) {
    }

    record RunReconciliation(UUID statementId) {
    }
}
