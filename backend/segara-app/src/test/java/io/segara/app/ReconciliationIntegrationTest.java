package io.segara.app;

import io.segara.app.persistence.repository.OutboxJpaRepository;
import io.segara.app.web.dto.AccountResponse;
import io.segara.app.web.dto.JournalEntryResponse;
import io.segara.app.web.dto.LoginResponse;
import io.segara.app.web.dto.ReconciliationResponse;
import io.segara.app.web.dto.StatementResponse;
import io.segara.app.web.error.ApiError;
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

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("h2")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ReconciliationIntegrationTest {

    private static final String TODAY = LocalDate.now(ZoneOffset.UTC).toString();

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private OutboxJpaRepository outboxRepository;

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
    void importsAStatementReconcilesAndReturnsBreaks() {
        AccountResponse cash = openAccount("Statement cash", "ASSET");
        AccountResponse equity = openAccount("Statement equity", "EQUITY");
        AccountResponse expense = openAccount("Statement expense", "EXPENSE");
        AccountResponse income = openAccount("Statement income", "REVENUE");

        postEntry("Opening", "OB-1", List.of(
                new Line(UUID.fromString(cash.id()), new BigDecimal("1000.00")),
                new Line(UUID.fromString(equity.id()), new BigDecimal("-1000.00"))));
        postEntry("Payment", "PAY-1", List.of(
                new Line(UUID.fromString(cash.id()), new BigDecimal("-150.00")),
                new Line(UUID.fromString(expense.id()), new BigDecimal("150.00"))));
        postEntry("Interest", "IN-1", List.of(
                new Line(UUID.fromString(cash.id()), new BigDecimal("50.00")),
                new Line(UUID.fromString(income.id()), new BigDecimal("-50.00"))));
        postEntry("Unmatched ledger posting", "INTEREST", List.of(
                new Line(UUID.fromString(cash.id()), new BigDecimal("10.00")),
                new Line(UUID.fromString(income.id()), new BigDecimal("-10.00"))));

        String csv = String.join("\n",
                "date,reference,amount,description",
                TODAY + ",OB-1,1000.00,Opening balance",
                TODAY + ",PAY-1,-150.00,Supplier payment",
                TODAY + ",IN-1,50.00,Interest received",
                TODAY + ",BANK-FEE,-25.00,Account maintenance fee",
                "");

        ResponseEntity<StatementResponse> imported = importCsv(cash.id(), csv.getBytes(
                StandardCharsets.UTF_8));
        assertEquals(HttpStatus.CREATED, imported.getStatusCode(), String.valueOf(imported.getBody()));
        StatementResponse statement = imported.getBody();
        assertNotNull(statement);
        assertEquals("IMPORTED", statement.status());
        assertEquals(4, statement.lines().size());
        assertEquals(0, new BigDecimal("875.00").compareTo(statement.closingBalance()));

        ResponseEntity<StatementResponse> fetched = get(
                "/v1/statements/{id}", StatementResponse.class, statement.id());
        assertEquals(HttpStatus.OK, fetched.getStatusCode());
        assertEquals(4, fetched.getBody().lines().size());

        ResponseEntity<ReconciliationResponse> reconciled = restTemplate.exchange(
                "/v1/reconciliations",
                HttpMethod.POST,
                new HttpEntity<>(
                        new RunReconciliation(UUID.fromString(statement.id())),
                        tokenHeaders(checkerToken)),
                ReconciliationResponse.class);
        assertEquals(HttpStatus.CREATED, reconciled.getStatusCode(),
                String.valueOf(reconciled.getBody()));
        ReconciliationResponse run = reconciled.getBody();
        assertNotNull(run);

        assertEquals(3, run.matchedCount());
        assertEquals(1, run.unmatchedStatementCount());
        assertEquals(1, run.unmatchedLedgerCount());
        assertEquals(3, run.breakCount());
        assertEquals(0, new BigDecimal("910.00").compareTo(run.ledgerClosingBalance()));
        assertEquals(0, new BigDecimal("875.00").compareTo(run.statementClosingBalance()));
        assertTrue(run.breaks().stream().anyMatch(b -> b.type().equals("UNMATCHED_STATEMENT")));
        assertTrue(run.breaks().stream().anyMatch(b -> b.type().equals("UNMATCHED_LEDGER")));
        assertTrue(run.breaks().stream().anyMatch(b -> b.type().equals("BALANCE_MISMATCH")));
        assertEquals("BANK-FEE", run.unmatchedStatement().get(0).reference());
        assertEquals("INTEREST", run.unmatchedLedger().get(0).reference());

        ResponseEntity<ReconciliationResponse> fetchedRun = get(
                "/v1/reconciliations/{id}", ReconciliationResponse.class, run.id());
        assertEquals(HttpStatus.OK, fetchedRun.getStatusCode());
        assertEquals(3, fetchedRun.getBody().breakCount());

        assertTrue(outboxRepository.findAll().stream()
                .anyMatch(event -> event.getEventType().equals("statement.imported")));
        assertTrue(outboxRepository.findAll().stream()
                .anyMatch(event -> event.getEventType().equals("reconciliation.completed")));
    }

    @Test
    void rejectsMalformedCsvWithAClearError() {
        AccountResponse cash = openAccount("Malformed cash", "ASSET");
        String csv = "date,reference,amount,description\n"
                + TODAY + ",BAD,not-a-number,Broken row\n";

        ResponseEntity<ApiError> response = restTemplate.exchange(
                "/v1/statements/import?accountId=" + cash.id(),
                HttpMethod.POST,
                multipart(csv.getBytes(StandardCharsets.UTF_8)),
                ApiError.class);

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().message().contains("invalid amount"));
    }

    private ResponseEntity<StatementResponse> importCsv(String accountId, byte[] content) {
        return restTemplate.exchange(
                "/v1/statements/import?accountId=" + accountId,
                HttpMethod.POST,
                multipart(content),
                StatementResponse.class);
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

    private HttpEntity<MultiValueMap<String, Object>> multipart(byte[] content) {
        ByteArrayResource file = new ByteArrayResource(content) {
            @Override
            public String getFilename() {
                return "statement.csv";
            }
        };
        MultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
        parts.add("file", file);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        headers.setBearerAuth(makerToken);
        return new HttpEntity<>(parts, headers);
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

    private void postEntry(String description, String reference, List<Line> lines) {
        ResponseEntity<JournalEntryResponse> response = restTemplate.postForEntity(
                "/v1/ledger/entries",
                new HttpEntity<>(new PostEntry(description, reference, lines), jsonHeaders()),
                JournalEntryResponse.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode(), String.valueOf(response.getBody()));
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

    record Login(String username, String password) {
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
