package io.segara.app.web.error;

import io.segara.domain.exceptions.ConcurrentIdempotencyException;
import io.segara.domain.exceptions.DuplicateIdempotencyKeyException;
import io.segara.domain.exceptions.IllegalStateTransitionException;
import io.segara.domain.exceptions.InsufficientFundsException;
import io.segara.domain.exceptions.InvalidCredentialsException;
import io.segara.domain.exceptions.NotFoundException;
import io.segara.domain.exceptions.PaymentBatchFormatException;
import io.segara.domain.exceptions.StatementFormatException;
import io.segara.domain.exceptions.UnauthorizedException;
import io.segara.domain.exceptions.UnbalancedEntryException;
import io.segara.domain.exceptions.UserInactiveException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.core.MethodParameter;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    private static MockHttpServletRequest request() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/v1/payments/42");
        return request;
    }

    private static void assertStatus(
            ResponseEntity<ApiError> response, HttpStatus expected, String expectedMessage) {
        assertEquals(expected, response.getStatusCode());
        ApiError body = response.getBody();
        assertNotNull(body);
        assertEquals(expected.value(), body.status());
        assertEquals(expected.getReasonPhrase(), body.error());
        assertEquals(expectedMessage, body.message());
        assertEquals("/v1/payments/42", body.path());
        assertNotNull(body.timestamp());
        assertFalse(body.toString().contains("\tat "), "no stack trace in the body");
        assertFalse(body.toString().contains("io.segara."), "no internal class names");
    }

    private static MethodParameter parameter(String methodName) throws NoSuchMethodException {
        Method method = GlobalExceptionHandlerTest.class
                .getDeclaredMethod(methodName, String.class);
        return new MethodParameter(method, 0);
    }

    private static void sample(String value) {
        // Only used to obtain a MethodParameter for Spring exception constructors.
    }

    @Test
    void mapsNotFoundTo404() {
        assertStatus(
                handler.handleNotFound(NotFoundException.of("payment", "42"), request()),
                HttpStatus.NOT_FOUND,
                "payment not found: 42");
    }

    @Test
    void mapsBothIdempotencyConflictsTo409() {
        assertStatus(
                handler.handleIdempotencyConflict(
                        new DuplicateIdempotencyKeyException("key reused"), request()),
                HttpStatus.CONFLICT,
                "key reused");

        assertStatus(
                handler.handleConcurrentIdempotency(
                        new ConcurrentIdempotencyException("internal detail"), request()),
                HttpStatus.CONFLICT,
                "a concurrent request with the same idempotency key is still in flight");
    }

    @Test
    void mapsIllegalTransitionsTo409() {
        assertStatus(
                handler.handleIllegalTransition(
                        new IllegalStateTransitionException("cannot settle payment"), request()),
                HttpStatus.CONFLICT,
                "cannot settle payment");
    }

    @Test
    void mapsDomainValidationFailuresTo422() {
        assertStatus(
                handler.handleUnbalanced(
                        new UnbalancedEntryException("entry does not balance"), request()),
                HttpStatus.UNPROCESSABLE_ENTITY,
                "entry does not balance");
        assertStatus(
                handler.handleStatementFormat(
                        new StatementFormatException("bad statement"), request()),
                HttpStatus.UNPROCESSABLE_ENTITY,
                "bad statement");
        assertStatus(
                handler.handlePaymentBatchFormat(
                        new PaymentBatchFormatException("bad batch"), request()),
                HttpStatus.UNPROCESSABLE_ENTITY,
                "bad batch");
        assertStatus(
                handler.handleInsufficientFunds(
                        new InsufficientFundsException("insufficient funds"), request()),
                HttpStatus.UNPROCESSABLE_ENTITY,
                "insufficient funds");
    }

    @Test
    void mapsAuthenticationFailuresTo401() {
        assertStatus(
                handler.handleUnauthenticated(new InvalidCredentialsException(), request()),
                HttpStatus.UNAUTHORIZED,
                "invalid username or password");
        assertStatus(
                handler.handleUnauthenticated(new UserInactiveException("maker"), request()),
                HttpStatus.UNAUTHORIZED,
                "authentication required");
        assertStatus(
                handler.handleUnauthenticated(new UnauthorizedException("bad token"), request()),
                HttpStatus.UNAUTHORIZED,
                "authentication required");
        assertStatus(
                handler.handleUnauthenticated(new BadCredentialsException("nope"), request()),
                HttpStatus.UNAUTHORIZED,
                "authentication required");
    }

    @Test
    void mapsAccessDeniedTo403() {
        assertStatus(
                handler.handleAccessDenied(new AccessDeniedException("denied"), request()),
                HttpStatus.FORBIDDEN,
                "insufficient role for this operation");
    }

    @Test
    void mapsClientInputErrorsTo400() throws Exception {
        assertStatus(
                handler.handleBadRequest(new IllegalArgumentException("bad amount"), request()),
                HttpStatus.BAD_REQUEST,
                "bad amount");

        assertStatus(
                handler.handleBadRequest(
                        new HttpMessageNotReadableException(
                                "parse error", new MockHttpInputMessage(new byte[0])),
                        request()),
                HttpStatus.BAD_REQUEST,
                "malformed request body");

        ResponseEntity<ApiError> typeMismatch = handler.handleBadRequest(
                new MethodArgumentTypeMismatchException(
                        "abc", java.util.UUID.class, "id", parameter("sample"), null),
                request());
        assertEquals(HttpStatus.BAD_REQUEST, typeMismatch.getStatusCode());
        assertNotNull(typeMismatch.getBody());
        assertFalse(typeMismatch.getBody().message().isBlank());
    }

    @Test
    void mapsBeanValidationErrorsTo400WithTheFirstFieldMessage() throws Exception {
        BeanPropertyBindingResult bindingResult =
                new BeanPropertyBindingResult(new Object(), "initiatePayment");
        bindingResult.addError(new FieldError(
                "initiatePayment", "amount", "must be positive"));
        MethodArgumentNotValidException error = new MethodArgumentNotValidException(
                parameter("sample"), bindingResult);

        assertStatus(
                handler.handleValidation(error, request()),
                HttpStatus.BAD_REQUEST,
                "amount: must be positive");
    }

    @Test
    void mapsAMissingHeaderTo400() throws Exception {
        assertStatus(
                handler.handleMissingHeader(
                        new MissingRequestHeaderException(
                                "Idempotency-Key", parameter("sample")),
                        request()),
                HttpStatus.BAD_REQUEST,
                "missing required header: Idempotency-Key");
    }

    @Test
    void mapsDataIntegrityViolationsTo409WithoutLeakingDetails() {
        assertStatus(
                handler.handleDataIntegrity(
                        new DataIntegrityViolationException("duplicate key value (secret)"),
                        request()),
                HttpStatus.CONFLICT,
                "request conflicts with existing data (possible duplicate idempotency key)");
    }

    @Test
    void mapsUnexpectedFailuresTo500WithoutInternalDetail() {
        assertStatus(
                handler.handleUnexpected(new RuntimeException("secret-detail"), request()),
                HttpStatus.INTERNAL_SERVER_ERROR,
                "internal server error");
    }

    @Test
    void leavesTheApiErrorFreeOfExceptionMetadata() {
        ApiError body = handler.handleNotFound(
                NotFoundException.of("payment", "42"), request()).getBody();

        assertNotNull(body);
        assertTrue(body.message().contains("payment not found"));
        assertFalse(body.toString().contains("NotFoundException"));
    }
}
