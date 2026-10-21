package io.segara.app;

import io.segara.app.web.dto.AccountResponse;
import io.segara.app.web.dto.LoginResponse;
import io.segara.app.web.dto.PaymentResponse;
import io.segara.app.web.dto.UserResponse;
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
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("h2")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class AuthIntegrationTest {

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
    void loginReturnsASignedTokenAndTheUserRole() {
        ResponseEntity<LoginResponse> response = restTemplate.postForEntity(
                "/v1/auth/login",
                new HttpEntity<>(new Login("admin", "admin123"), baseJsonHeaders()),
                LoginResponse.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().token().split("\\.").length == 3);
        assertEquals("Bearer", response.getBody().tokenType());
        assertEquals("ADMIN", response.getBody().user().role());
    }

    @Test
    void rejectsWrongCredentialsWith401() {
        ResponseEntity<ApiError> response = restTemplate.postForEntity(
                "/v1/auth/login",
                new HttpEntity<>(new Login("admin", "wrong-password"), baseJsonHeaders()),
                ApiError.class);

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("invalid username or password", response.getBody().message());
    }

    @Test
    void protectedEndpointsRequireABearerToken() {
        ResponseEntity<ApiError> noToken = restTemplate.getForEntity(
                "/v1/accounts", ApiError.class);
        assertEquals(HttpStatus.UNAUTHORIZED, noToken.getStatusCode());

        HttpHeaders spoofed = baseJsonHeaders();
        spoofed.set("X-Tenant-Id", "00000000-0000-0000-0000-000000000001");
        spoofed.set("X-User-Id", "11111111-1111-1111-1111-111111111111");
        ResponseEntity<ApiError> headersOnly = restTemplate.exchange(
                "/v1/accounts",
                HttpMethod.GET,
                new HttpEntity<>(spoofed),
                ApiError.class);
        assertEquals(HttpStatus.UNAUTHORIZED, headersOnly.getStatusCode());
    }

    @Test
    void invalidTokensAreRejectedWith401() {
        ResponseEntity<ApiError> response = restTemplate.exchange(
                "/v1/accounts",
                HttpMethod.GET,
                new HttpEntity<>(tokenHeaders("not-a-jwt")),
                ApiError.class);

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
    }

    @Test
    void meReturnsTheAuthenticatedPrincipal() {
        ResponseEntity<UserResponse> response = restTemplate.exchange(
                "/v1/auth/me",
                HttpMethod.GET,
                new HttpEntity<>(tokenHeaders(makerToken)),
                UserResponse.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("maker", response.getBody().username());
        assertEquals("MAKER", response.getBody().role());
    }

    @Test
    void roleMatrixIsEnforcedOnPaymentActions() {
        AccountResponse source = openAccount("RBAC source", "ASSET");
        AccountResponse destination = openAccount("RBAC destination", "ASSET");

        AccountResponse equity = openAccount("RBAC equity", "EQUITY");
        postEntry(equity, source);

        ResponseEntity<ApiError> checkerInitiate = initiate(
                "rbac-checker-initiate", checkerToken, source, destination, "10.00");
        assertEquals(HttpStatus.FORBIDDEN, checkerInitiate.getStatusCode());

        ResponseEntity<PaymentResponse> initiated = restTemplate.exchange(
                "/v1/payments",
                HttpMethod.POST,
                new HttpEntity<>(
                        new Initiate(
                                UUID.fromString(source.id()),
                                UUID.fromString(destination.id()),
                                new BigDecimal("10.00"),
                                "RBAC"),
                        idempotencyHeaders("rbac-maker-initiate", makerToken)),
                PaymentResponse.class);
        assertEquals(HttpStatus.CREATED, initiated.getStatusCode());
        assertNotNull(initiated.getBody());

        ResponseEntity<ApiError> makerApprove = restTemplate.exchange(
                "/v1/payments/{id}/approve",
                HttpMethod.POST,
                new HttpEntity<>(tokenHeaders(makerToken)),
                ApiError.class,
                initiated.getBody().id());
        assertEquals(HttpStatus.FORBIDDEN, makerApprove.getStatusCode());

        ResponseEntity<PaymentResponse> checkerApprove = restTemplate.exchange(
                "/v1/payments/{id}/approve",
                HttpMethod.POST,
                new HttpEntity<>(tokenHeaders(checkerToken)),
                PaymentResponse.class,
                initiated.getBody().id());
        assertEquals(HttpStatus.OK, checkerApprove.getStatusCode());
        assertEquals("APPROVED", checkerApprove.getBody().status());
    }

    @Test
    void domainMakerCheckerRuleStillBlocksAdminSelfApproval() {
        AccountResponse source = openAccount("Self approval source", "ASSET");
        AccountResponse destination = openAccount("Self approval destination", "ASSET");
        AccountResponse equity = openAccount("Self approval equity", "EQUITY");
        postEntry(equity, source);

        ResponseEntity<PaymentResponse> initiated = restTemplate.exchange(
                "/v1/payments",
                HttpMethod.POST,
                new HttpEntity<>(
                        new Initiate(
                                UUID.fromString(source.id()),
                                UUID.fromString(destination.id()),
                                new BigDecimal("5.00"),
                                "Self approval"),
                        idempotencyHeaders("rbac-admin-self", adminToken)),
                PaymentResponse.class);
        assertEquals(HttpStatus.CREATED, initiated.getStatusCode());

        ResponseEntity<ApiError> selfApproval = restTemplate.exchange(
                "/v1/payments/{id}/approve",
                HttpMethod.POST,
                new HttpEntity<>(tokenHeaders(adminToken)),
                ApiError.class,
                initiated.getBody().id());
        assertEquals(HttpStatus.CONFLICT, selfApproval.getStatusCode());
        assertNotNull(selfApproval.getBody());
        assertTrue(selfApproval.getBody().message().contains("maker-checker"));
    }

    @Test
    void onlyAdminsCanCreateUsers() {
        String username = "newmaker" + UUID.randomUUID().toString().substring(0, 8);
        CreateUser newUser = new CreateUser(username, "newuser123", "MAKER");

        ResponseEntity<ApiError> makerAttempt = restTemplate.exchange(
                "/v1/users",
                HttpMethod.POST,
                new HttpEntity<>(newUser, tokenHeaders(makerToken)),
                ApiError.class);
        assertEquals(HttpStatus.FORBIDDEN, makerAttempt.getStatusCode());

        ResponseEntity<UserResponse> created = restTemplate.exchange(
                "/v1/users",
                HttpMethod.POST,
                new HttpEntity<>(newUser, tokenHeaders(adminToken)),
                UserResponse.class);
        assertEquals(HttpStatus.CREATED, created.getStatusCode());
        assertNotNull(created.getBody());
        assertEquals(username, created.getBody().username());
        assertEquals("MAKER", created.getBody().role());

        String token = login(username, "newuser123");
        assertNotNull(token);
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

    private AccountResponse openAccount(String name, String type) {
        ResponseEntity<AccountResponse> response = restTemplate.exchange(
                "/v1/accounts",
                HttpMethod.POST,
                new HttpEntity<>(new OpenAccount(name, type, "USD", 2), tokenHeaders(adminToken)),
                AccountResponse.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        return response.getBody();
    }

    private void postEntry(AccountResponse destination, AccountResponse source) {
        ResponseEntity<String> response = restTemplate.exchange(
                "/v1/ledger/entries",
                HttpMethod.POST,
                new HttpEntity<>(
                        new PostEntry("RBAC funding", "RBAC-1", java.util.List.of(
                                new Line(UUID.fromString(source.id()), new BigDecimal("100.00")),
                                new Line(UUID.fromString(destination.id()), new BigDecimal("-100.00")))),
                        tokenHeaders(adminToken)),
                String.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode(), response.getBody());
    }

    private ResponseEntity<ApiError> initiate(
            String key,
            String token,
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
                                "RBAC"),
                        idempotencyHeaders(key, token)),
                ApiError.class);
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

    record PostEntry(String description, String reference, java.util.List<Line> lines) {
    }

    record Initiate(
            UUID sourceAccountId,
            UUID destinationAccountId,
            BigDecimal amount,
            String reference) {
    }

    record CreateUser(String username, String password, String role) {
    }
}
