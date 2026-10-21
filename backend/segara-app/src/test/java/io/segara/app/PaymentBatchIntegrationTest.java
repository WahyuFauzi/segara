package io.segara.app;

import io.segara.app.web.dto.AccountResponse;
import io.segara.app.web.dto.LoginResponse;
import io.segara.app.web.dto.PaymentBatchResponse;
import io.segara.app.web.dto.PaymentResponse;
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
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("h2")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class PaymentBatchIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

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
    void importsBatchCreatesPaymentsAndSupportsReimportAndApprovalFlow() {
        AccountResponse source = openAccount("Batch source", "ASSET", "USD", 2);
        AccountResponse first = openAccount("Batch first", "ASSET", "USD", 2);
        AccountResponse second = openAccount("Batch second", "ASSET", "USD", 2);
        AccountResponse equity = openAccount("Batch equity", "EQUITY", "USD", 2);
        fund(source, equity, "1000.00");

        byte[] csv = csv(
                header(),
                first.id() + ",125.00,Supplier invoice",
                second.id() + ",80.50,Hosting");
        ResponseEntity<PaymentBatchResponse> imported = importCsv(source.id(), csv, makerToken);
        assertEquals(HttpStatus.CREATED, imported.getStatusCode(),
                String.valueOf(imported.getBody()));
        PaymentBatchResponse batch = imported.getBody();
        assertNotNull(batch);
        assertEquals("PROCESSED", batch.status());
        assertEquals(2, batch.lineCount());
        assertEquals(2, batch.successCount());
        assertEquals(0, batch.failureCount());
        assertEquals(source.id(), batch.sourceAccountId());
        assertEquals(2, batch.lines().size());
        assertTrue(batch.lines().stream().allMatch(line -> line.paymentId() != null));
        assertNull(batch.lines().get(0).error());

        ResponseEntity<PaymentBatchResponse> fetched = restTemplate.exchange(
                "/v1/payment-batches/{id}",
                HttpMethod.GET,
                new HttpEntity<>(tokenHeaders(adminToken)),
                PaymentBatchResponse.class,
                batch.id());
        assertEquals(HttpStatus.OK, fetched.getStatusCode());
        assertEquals(2, fetched.getBody().lines().size());

        ResponseEntity<PaymentBatchResponse[]> listed = restTemplate.exchange(
                "/v1/payment-batches",
                HttpMethod.GET,
                new HttpEntity<>(tokenHeaders(adminToken)),
                PaymentBatchResponse[].class);
        assertEquals(HttpStatus.OK, listed.getStatusCode());
        assertTrue(Arrays.stream(listed.getBody())
                .anyMatch(item -> item.id().equals(batch.id())));

        PaymentResponse[] afterImport = payments();
        List<PaymentResponse> batchPayments = Arrays.stream(afterImport)
                .filter(payment -> payment.idempotencyKey().startsWith("bulk:" + batch.id() + ":"))
                .toList();
        assertEquals(2, batchPayments.size());
        assertEquals("PENDING_APPROVAL", batchPayments.get(0).status());
        assertTrue(batchPayments.stream().allMatch(payment ->
                payment.idempotencyKey().contains(":row:") && payment.reference().startsWith("bulk:")));

        // Re-importing the same file returns the same batch and adds no payments.
        ResponseEntity<PaymentBatchResponse> reimported = importCsv(source.id(), csv, makerToken);
        assertEquals(HttpStatus.CREATED, reimported.getStatusCode());
        assertEquals(batch.id(), reimported.getBody().id());
        PaymentResponse[] afterReimport = payments();
        assertEquals(2, Arrays.stream(afterReimport)
                .filter(payment -> payment.idempotencyKey().startsWith("bulk:" + batch.id() + ":"))
                .count());
        assertEquals(afterImport.length, afterReimport.length);

        // Resulting payments follow the normal maker-checker flow.
        PaymentResponse payment = batchPayments.get(0);
        ResponseEntity<PaymentResponse> approved = restTemplate.exchange(
                "/v1/payments/{id}/approve",
                HttpMethod.POST,
                new HttpEntity<>(tokenHeaders(checkerToken)),
                PaymentResponse.class,
                payment.id());
        assertEquals(HttpStatus.OK, approved.getStatusCode());
        assertEquals("APPROVED", approved.getBody().status());

        ResponseEntity<PaymentResponse> settled = restTemplate.exchange(
                "/v1/payments/{id}/settle",
                HttpMethod.POST,
                new HttpEntity<>(tokenHeaders(checkerToken)),
                PaymentResponse.class,
                payment.id());
        assertEquals(HttpStatus.OK, settled.getStatusCode());
        assertEquals("SETTLED", settled.getBody().status());
    }

    @Test
    void reportsPerRowFailuresWithoutAbortingTheBatch() {
        AccountResponse source = openAccount("Partial source", "ASSET", "USD", 2);
        AccountResponse good = openAccount("Partial good", "ASSET", "USD", 2);
        AccountResponse equity = openAccount("Partial equity", "EQUITY", "USD", 2);
        fund(source, equity, "1000.00");

        byte[] csv = csv(
                header(),
                good.id() + ",10.00,Valid row",
                "not-a-uuid,5.00,Bad destination",
                good.id() + ",not-a-number,Bad amount",
                good.id() + ",-1.00,Negative amount",
                UUID.randomUUID() + ",7.00,Unknown destination");
        ResponseEntity<PaymentBatchResponse> imported = importCsv(source.id(), csv, makerToken);

        assertEquals(HttpStatus.CREATED, imported.getStatusCode(),
                String.valueOf(imported.getBody()));
        PaymentBatchResponse batch = imported.getBody();
        assertEquals("PARTIAL_FAILURE", batch.status());
        assertEquals(5, batch.lineCount());
        assertEquals(1, batch.successCount());
        assertEquals(4, batch.failureCount());

        assertEquals("SUCCEEDED", batch.lines().get(0).status());
        assertNotNull(batch.lines().get(0).paymentId());

        assertEquals("FAILED", batch.lines().get(1).status());
        assertTrue(batch.lines().get(1).error().contains("invalid destinationAccountId"));

        assertEquals("FAILED", batch.lines().get(2).status());
        assertTrue(batch.lines().get(2).error().contains("invalid amount"));

        assertEquals("FAILED", batch.lines().get(3).status());
        assertTrue(batch.lines().get(3).error().contains("greater than zero"));

        assertEquals("FAILED", batch.lines().get(4).status());
        assertTrue(batch.lines().get(4).error().contains("not found"));

        assertEquals(1, Arrays.stream(payments())
                .filter(payment -> payment.idempotencyKey()
                        .startsWith("bulk:" + batch.id() + ":"))
                .count());
    }

    @Test
    void rejectsMalformedHeaderAsUnprocessable() {
        AccountResponse source = openAccount("Malformed batch source", "ASSET", "USD", 2);
        byte[] csv = csv(
                "date,reference,amount",
                "2026-10-19,BAD,10.00");

        ResponseEntity<ApiError> response = restTemplate.exchange(
                "/v1/payment-batches/import?sourceAccountId=" + source.id(),
                HttpMethod.POST,
                multipart(csv, makerToken),
                ApiError.class);

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().message().contains("invalid CSV header"));
    }

    @Test
    void checkerCannotImportABatch() {
        AccountResponse source = openAccount("Gate source", "ASSET", "USD", 2);
        AccountResponse destination = openAccount("Gate destination", "ASSET", "USD", 2);
        byte[] csv = csv(header(), destination.id() + ",1.00,Gated");

        ResponseEntity<ApiError> response = restTemplate.exchange(
                "/v1/payment-batches/import?sourceAccountId=" + source.id(),
                HttpMethod.POST,
                multipart(csv, checkerToken),
                ApiError.class);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("insufficient role for this operation", response.getBody().message());
    }

    private String header() {
        return "destinationAccountId,amount,description";
    }

    private byte[] csv(String... lines) {
        return (String.join("\n", lines) + "\n").getBytes(StandardCharsets.UTF_8);
    }

    private ResponseEntity<PaymentBatchResponse> importCsv(
            String sourceAccountId, byte[] content, String token) {
        return restTemplate.exchange(
                "/v1/payment-batches/import?sourceAccountId=" + sourceAccountId,
                HttpMethod.POST,
                multipart(content, token),
                PaymentBatchResponse.class);
    }

    private HttpEntity<MultiValueMap<String, Object>> multipart(byte[] content, String token) {
        ByteArrayResource file = new ByteArrayResource(content) {
            @Override
            public String getFilename() {
                return "payments.csv";
            }
        };
        MultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
        parts.add("file", file);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        headers.setBearerAuth(token);
        return new HttpEntity<>(parts, headers);
    }

    private PaymentResponse[] payments() {
        ResponseEntity<PaymentResponse[]> response = restTemplate.exchange(
                "/v1/payments",
                HttpMethod.GET,
                new HttpEntity<>(tokenHeaders(adminToken)),
                PaymentResponse[].class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        return response.getBody();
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

    private AccountResponse openAccount(
            String name, String type, String assetCode, int assetScale) {
        ResponseEntity<AccountResponse> response = restTemplate.postForEntity(
                "/v1/accounts",
                new HttpEntity<>(
                        new OpenAccount(
                                name + " " + UUID.randomUUID(), type, assetCode, assetScale),
                        tokenHeaders(adminToken)),
                AccountResponse.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode(),
                String.valueOf(response.getBody()));
        assertNotNull(response.getBody());
        return response.getBody();
    }

    private void fund(AccountResponse source, AccountResponse equity, String amount) {
        ResponseEntity<String> response = restTemplate.exchange(
                "/v1/ledger/entries",
                HttpMethod.POST,
                new HttpEntity<>(
                        new PostEntry("Opening funds", "BULK-OPEN", List.of(
                                new Line(UUID.fromString(source.id()), new BigDecimal(amount)),
                                new Line(UUID.fromString(equity.id()),
                                        new BigDecimal(amount).negate()))),
                        tokenHeaders(adminToken)),
                String.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode(), response.getBody());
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
}
