package io.segara.app;

import io.segara.app.web.dto.AccountResponse;
import io.segara.app.web.dto.LoginResponse;
import io.segara.app.web.dto.PaymentResponse;
import io.segara.app.web.error.ApiError;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("h2")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Import(PaymentEdgeCaseIntegrationTest.BoomConfiguration.class)
class PaymentEdgeCaseIntegrationTest {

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
    void concurrentRequestsWithTheSameKeyCreateExactlyOnePayment() throws Exception {
        AccountResponse source = openAccount("Concurrent source", "ASSET");
        AccountResponse destination = openAccount("Concurrent destination", "ASSET");
        fund(source);
        String key = "concurrent-" + UUID.randomUUID();

        Callable<ResponseEntity<String>> call = () ->
                initiateRawString(key, source, destination, "10.00");

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<ResponseEntity<String>>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < 2; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    start.await(5, TimeUnit.SECONDS);
                    return call.call();
                }));
            }
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();

            List<ResponseEntity<String>> responses = new ArrayList<>();
            for (Future<ResponseEntity<String>> future : futures) {
                responses.add(future.get(20, TimeUnit.SECONDS));
            }

            List<PaymentResponse> created = new ArrayList<>();
            for (ResponseEntity<String> response : responses) {
                assertTrue(!response.getStatusCode().is5xxServerError(), "no server errors");
                if (response.getStatusCode() == HttpStatus.CREATED) {
                    created.add(objectMapper.readValue(response.getBody(), PaymentResponse.class));
                } else {
                    assertEquals(HttpStatus.CONFLICT, response.getStatusCode(),
                            "loser must be a clean conflict");
                }
            }
            assertTrue(created.size() >= 1, "one request must win");
            created.forEach(payment -> assertEquals(key, payment.idempotencyKey()));

            List<PaymentResponse> matching = Arrays.stream(payments())
                    .filter(payment -> key.equals(payment.idempotencyKey()))
                    .toList();
            assertEquals(1, matching.size(), "exactly one payment for the key");

            if (created.size() == 2) {
                assertEquals(created.get(0).id(), created.get(1).id(),
                        "both winners are the same payment");
            }
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void rejectsZeroNegativeAndOverscaleAmounts() {
        AccountResponse source = openAccount("Bounds source", "ASSET");
        AccountResponse destination = openAccount("Bounds destination", "ASSET");
        fund(source);

        assertRejected("bounds-zero", source, destination, "0");
        assertRejected("bounds-negative", source, destination, "-1.00");
        assertRejected("bounds-overscale", source, destination, "1.005");

        List<String> keys = Arrays.stream(payments())
                .map(PaymentResponse::idempotencyKey)
                .toList();
        assertFalse(keys.contains("bounds-zero"));
        assertFalse(keys.contains("bounds-negative"));
        assertFalse(keys.contains("bounds-overscale"));
    }

    @Test
    void doubleSettleIsRejected() {
        AccountResponse source = openAccount("Double settle source", "ASSET");
        AccountResponse destination = openAccount("Double settle destination", "ASSET");
        fund(source);

        PaymentResponse payment = initiate("double-settle-key", source, destination, "12.00");
        approve(payment.id());
        assertEquals(HttpStatus.OK, settle(payment.id()).getStatusCode());

        ResponseEntity<ApiError> second = settleExpectingError(payment.id());
        assertEquals(HttpStatus.CONFLICT, second.getStatusCode());
        assertNotNull(second.getBody());
        assertTrue(second.getBody().message().contains("cannot settle"));
    }

    @Test
    void unexpectedErrorsReturnACleanBodyWithoutInternalDetail() {
        ResponseEntity<ApiError> response = restTemplate.exchange(
                "/v1/test/boom",
                HttpMethod.GET,
                new HttpEntity<>(tokenHeaders(adminToken)),
                ApiError.class);

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("internal server error", response.getBody().message());
        String rendered = response.getBody().toString();
        assertFalse(rendered.contains("secret-detail"));
        assertFalse(rendered.contains("IllegalStateException"));
        assertFalse(rendered.contains("io.segara.app"));
    }

    private void assertRejected(
            String key, AccountResponse source, AccountResponse destination, String amount) {
        ResponseEntity<ApiError> response = initiateRawExpecting(key, source, destination, amount);
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode(),
                amount + " -> " + response.getBody());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().message().isBlank());
    }

    private void fund(AccountResponse source) {
        AccountResponse equity = openAccount("Bounds equity " + UUID.randomUUID(), "EQUITY");
        ResponseEntity<String> response = restTemplate.exchange(
                "/v1/ledger/entries",
                HttpMethod.POST,
                new HttpEntity<>(
                        new PostEntry("Opening funds", "EDGE-1", List.of(
                                new Line(UUID.fromString(source.id()), new BigDecimal("1000.00")),
                                new Line(UUID.fromString(equity.id()), new BigDecimal("-1000.00")))),
                        tokenHeaders(adminToken)),
                String.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode(), response.getBody());
    }

    private AccountResponse openAccount(String name, String type) {
        ResponseEntity<AccountResponse> response = restTemplate.exchange(
                "/v1/accounts",
                HttpMethod.POST,
                new HttpEntity<>(
                        new OpenAccount(name + " " + UUID.randomUUID(), type, "USD", 2),
                        tokenHeaders(adminToken)),
                AccountResponse.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode(),
                String.valueOf(response.getBody()));
        return response.getBody();
    }

    private PaymentResponse initiate(
            String key, AccountResponse source, AccountResponse destination, String amount) {
        ResponseEntity<PaymentResponse> response = initiateRaw(
                key, source, destination, amount);
        assertEquals(HttpStatus.CREATED, response.getStatusCode(),
                String.valueOf(response.getBody()));
        return response.getBody();
    }

    private ResponseEntity<PaymentResponse> initiateRaw(
            String key, AccountResponse source, AccountResponse destination, String amount) {
        return restTemplate.exchange(
                "/v1/payments",
                HttpMethod.POST,
                new HttpEntity<>(
                        new Initiate(
                                UUID.fromString(source.id()),
                                UUID.fromString(destination.id()),
                                new BigDecimal(amount),
                                "Edge case"),
                        idempotencyHeaders(key, makerToken)),
                PaymentResponse.class);
    }

    private ResponseEntity<String> initiateRawString(
            String key, AccountResponse source, AccountResponse destination, String amount) {
        return restTemplate.exchange(
                "/v1/payments",
                HttpMethod.POST,
                new HttpEntity<>(
                        new Initiate(
                                UUID.fromString(source.id()),
                                UUID.fromString(destination.id()),
                                new BigDecimal(amount),
                                "Edge case"),
                        idempotencyHeaders(key, makerToken)),
                String.class);
    }

    private ResponseEntity<ApiError> initiateRawExpecting(
            String key, AccountResponse source, AccountResponse destination, String amount) {
        return restTemplate.exchange(
                "/v1/payments",
                HttpMethod.POST,
                new HttpEntity<>(
                        new Initiate(
                                UUID.fromString(source.id()),
                                UUID.fromString(destination.id()),
                                new BigDecimal(amount),
                                "Edge case"),
                        idempotencyHeaders(key, makerToken)),
                ApiError.class);
    }

    private ResponseEntity<PaymentResponse> settle(String paymentId) {
        return restTemplate.exchange(
                "/v1/payments/{id}/settle",
                HttpMethod.POST,
                new HttpEntity<>(tokenHeaders(checkerToken)),
                PaymentResponse.class,
                paymentId);
    }

    private ResponseEntity<ApiError> settleExpectingError(String paymentId) {
        return restTemplate.exchange(
                "/v1/payments/{id}/settle",
                HttpMethod.POST,
                new HttpEntity<>(tokenHeaders(checkerToken)),
                ApiError.class,
                paymentId);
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

    @TestConfiguration
    static class BoomConfiguration {

        @Bean
        BoomController boomController() {
            return new BoomController();
        }
    }

    @RestController
    static class BoomController {

        @GetMapping("/v1/test/boom")
        String boom() {
            throw new IllegalStateException("secret-detail should never reach the client");
        }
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
