package io.segara.domain.payments;

import io.segara.domain.common.AccountId;
import io.segara.domain.common.TenantId;
import io.segara.domain.common.UserId;
import io.segara.domain.exceptions.IllegalStateTransitionException;
import io.segara.domain.money.Asset;
import io.segara.domain.money.Money;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PaymentOrderTest {

    private static final TenantId TENANT = TenantId.of("00000000-0000-0000-0000-000000000001");
    private static final AccountId SOURCE = AccountId.random();
    private static final AccountId DESTINATION = AccountId.random();
    private static final UserId MAKER = UserId.random();
    private static final UserId CHECKER = UserId.random();
    private static final Instant NOW = Instant.parse("2026-10-19T00:00:00Z");

    private PaymentOrder payment() {
        return PaymentOrder.initiate(
                TENANT,
                SOURCE,
                DESTINATION,
                Money.of("100.00", Asset.USD),
                "Invoice 42",
                "key-1",
                MAKER,
                NOW);
    }

    @Test
    void followsTheHappyPathStateMachine() {
        PaymentOrder payment = payment();
        assertEquals(PaymentStatus.PENDING_APPROVAL, payment.status());

        payment.approve(CHECKER, NOW.plusSeconds(1));
        assertEquals(PaymentStatus.APPROVED, payment.status());
        assertEquals(CHECKER, payment.approvedBy());

        payment.settle(NOW.plusSeconds(2));
        assertEquals(PaymentStatus.SETTLED, payment.status());
    }

    @Test
    void preventsTheMakerFromApprovingTheirOwnPayment() {
        PaymentOrder payment = payment();

        assertThrows(IllegalStateTransitionException.class,
                () -> payment.approve(MAKER, NOW.plusSeconds(1)));
    }

    @Test
    void preventsSettlementBeforeApproval() {
        PaymentOrder payment = payment();

        assertThrows(IllegalStateTransitionException.class,
                () -> payment.settle(NOW.plusSeconds(1)));
    }

    @Test
    void preventsApprovalAfterRejection() {
        PaymentOrder payment = payment();
        payment.reject(CHECKER, NOW.plusSeconds(1));

        assertEquals(PaymentStatus.REJECTED, payment.status());
        assertThrows(IllegalStateTransitionException.class,
                () -> payment.approve(CHECKER, NOW.plusSeconds(2)));
    }

    @Test
    void rejectsNonPositiveAmountsAndSameAccounts() {
        assertThrows(IllegalArgumentException.class, () -> PaymentOrder.initiate(
                TENANT, SOURCE, DESTINATION, Money.zero(Asset.USD), null, "k", MAKER, NOW));
        assertThrows(IllegalArgumentException.class, () -> PaymentOrder.initiate(
                TENANT, SOURCE, SOURCE, Money.of("1.00", Asset.USD), null, "k", MAKER, NOW));
    }
}
