package io.segara.app.web;

import io.segara.app.web.dto.PaymentResponse;
import io.segara.core.usecase.payment.ApprovePayment;
import io.segara.core.usecase.payment.GetPayment;
import io.segara.core.usecase.payment.InitiatePayment;
import io.segara.core.usecase.payment.InitiatePaymentCommand;
import io.segara.core.usecase.payment.ListPayments;
import io.segara.core.usecase.payment.RejectPayment;
import io.segara.core.usecase.payment.SettlePayment;
import io.segara.domain.common.AccountId;
import io.segara.domain.common.PaymentId;
import io.segara.domain.common.TenantId;
import io.segara.domain.common.UserId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v1/payments")
public class PaymentController {

    private final InitiatePayment initiatePayment;
    private final ApprovePayment approvePayment;
    private final RejectPayment rejectPayment;
    private final SettlePayment settlePayment;
    private final GetPayment getPayment;
    private final ListPayments listPayments;
    private final RequestIdentityResolver identity;

    public PaymentController(
            InitiatePayment initiatePayment,
            ApprovePayment approvePayment,
            RejectPayment rejectPayment,
            SettlePayment settlePayment,
            GetPayment getPayment,
            ListPayments listPayments,
            RequestIdentityResolver identity) {
        this.initiatePayment = initiatePayment;
        this.approvePayment = approvePayment;
        this.rejectPayment = rejectPayment;
        this.settlePayment = settlePayment;
        this.getPayment = getPayment;
        this.listPayments = listPayments;
        this.identity = identity;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('MAKER', 'ADMIN')")
    public PaymentResponse initiate(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody InitiatePaymentRequest request) {
        if (idempotencyKey.isBlank() || idempotencyKey.length() > 255) {
            throw new IllegalArgumentException(
                    "Idempotency-Key must be 1-255 characters");
        }

        TenantId tenantId = identity.tenantId();
        UserId userId = identity.userId();
        InitiatePaymentCommand command = new InitiatePaymentCommand(
                tenantId,
                new AccountId(request.sourceAccountId()),
                new AccountId(request.destinationAccountId()),
                request.amount(),
                request.reference(),
                idempotencyKey,
                userId);

        try {
            return PaymentResponse.from(initiatePayment.execute(command));
        } catch (DataIntegrityViolationException conflict) {
            // Two concurrent requests used the same key. The winner committed;
            // replaying now returns that payment instead of surfacing a 409.
            return PaymentResponse.from(initiatePayment.execute(command));
        }
    }

    @GetMapping
    public List<PaymentResponse> list() {
        return listPayments.execute(identity.tenantId()).stream()
                .map(PaymentResponse::from)
                .toList();
    }

    @GetMapping("/{paymentId}")
    public PaymentResponse get(@PathVariable String paymentId) {
        return PaymentResponse.from(getPayment.execute(
                identity.tenantId(), PaymentId.of(paymentId)));
    }

    @PostMapping("/{paymentId}/approve")
    @PreAuthorize("hasAnyRole('CHECKER', 'ADMIN')")
    public PaymentResponse approve(@PathVariable String paymentId) {
        return PaymentResponse.from(approvePayment.execute(
                identity.tenantId(),
                PaymentId.of(paymentId),
                identity.userId()));
    }

    @PostMapping("/{paymentId}/reject")
    @PreAuthorize("hasAnyRole('CHECKER', 'ADMIN')")
    public PaymentResponse reject(@PathVariable String paymentId) {
        return PaymentResponse.from(rejectPayment.execute(
                identity.tenantId(),
                PaymentId.of(paymentId),
                identity.userId()));
    }

    @PostMapping("/{paymentId}/settle")
    @PreAuthorize("hasAnyRole('CHECKER', 'ADMIN')")
    public PaymentResponse settle(@PathVariable String paymentId) {
        return PaymentResponse.from(settlePayment.execute(
                identity.tenantId(), PaymentId.of(paymentId)));
    }

    public record InitiatePaymentRequest(
            @NotNull UUID sourceAccountId,
            @NotNull UUID destinationAccountId,
            @NotNull
            @DecimalMin(value = "0.0", inclusive = false)
            @Digits(integer = 18, fraction = 8)
            BigDecimal amount,
            @Size(max = 255) String reference) {
    }
}
