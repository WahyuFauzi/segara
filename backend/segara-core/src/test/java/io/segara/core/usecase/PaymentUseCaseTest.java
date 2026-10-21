package io.segara.core.usecase;

import io.segara.core.support.DirectTransactionRunner;
import io.segara.core.support.FakeSettlementRail;
import io.segara.core.support.FixedClock;
import io.segara.core.support.InMemoryAccountRepository;
import io.segara.core.support.InMemoryIdempotencyStore;
import io.segara.core.support.InMemoryJournalEntryRepository;
import io.segara.core.support.InMemoryPaymentRepository;
import io.segara.core.support.RecordingMetrics;
import io.segara.core.support.RecordingOutbox;
import io.segara.core.usecase.ledger.GetAccountBalance;
import io.segara.core.usecase.ledger.OpenAccount;
import io.segara.core.usecase.ledger.OpenAccountCommand;
import io.segara.core.usecase.ledger.PostJournalEntry;
import io.segara.core.usecase.payment.ApprovePayment;
import io.segara.core.usecase.payment.InitiatePayment;
import io.segara.core.usecase.payment.InitiatePaymentCommand;
import io.segara.core.usecase.payment.RejectPayment;
import io.segara.core.usecase.payment.SettlePayment;
import io.segara.domain.common.AccountId;
import io.segara.domain.common.PaymentId;
import io.segara.domain.common.TenantId;
import io.segara.domain.common.UserId;
import io.segara.domain.exceptions.DuplicateIdempotencyKeyException;
import io.segara.domain.exceptions.IllegalStateTransitionException;
import io.segara.domain.ledger.Account;
import io.segara.domain.ledger.AccountType;
import io.segara.domain.money.Asset;
import io.segara.domain.payments.PaymentOrder;
import io.segara.domain.payments.PaymentStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaymentUseCaseTest {

    private static final TenantId TENANT =
            TenantId.of("00000000-0000-0000-0000-000000000001");
    private static final UserId MAKER = UserId.random();
    private static final UserId CHECKER = UserId.random();

    private InMemoryPaymentRepository payments;
    private InMemoryIdempotencyStore idempotency;
    private InMemoryJournalEntryRepository entries;
    private RecordingOutbox outbox;
    private FakeSettlementRail rail;
    private RecordingMetrics metrics;
    private InitiatePayment initiatePayment;
    private ApprovePayment approvePayment;
    private RejectPayment rejectPayment;
    private SettlePayment settlePayment;
    private GetAccountBalance getBalance;
    private Account source;
    private Account destination;

    @BeforeEach
    void setUp() {
        InMemoryAccountRepository accounts = new InMemoryAccountRepository();
        payments = new InMemoryPaymentRepository();
        idempotency = new InMemoryIdempotencyStore();
        entries = new InMemoryJournalEntryRepository();
        outbox = new RecordingOutbox();
        rail = new FakeSettlementRail();
        metrics = new RecordingMetrics();
        FixedClock clock = new FixedClock(Instant.parse("2026-10-19T00:00:00Z"));
        DirectTransactionRunner transactions = new DirectTransactionRunner();

        OpenAccount openAccount = new OpenAccount(accounts, clock, transactions);
        PostJournalEntry postJournalEntry =
                new PostJournalEntry(accounts, entries, clock, transactions, metrics);
        initiatePayment = new InitiatePayment(
                accounts, payments, idempotency, outbox, clock, transactions, metrics);
        approvePayment = new ApprovePayment(payments, outbox, clock, transactions, metrics);
        rejectPayment = new RejectPayment(payments, outbox, clock, transactions, metrics);
        settlePayment = new SettlePayment(
                payments, rail, postJournalEntry, outbox, clock, transactions, metrics);
        getBalance = new GetAccountBalance(accounts, entries);

        source = openAccount.execute(new OpenAccountCommand(
                TENANT, "Source cash", AccountType.ASSET, Asset.USD));
        destination = openAccount.execute(new OpenAccountCommand(
                TENANT, "Destination cash", AccountType.ASSET, Asset.USD));
    }

    private InitiatePaymentCommand command(String key, String amount) {
        return new InitiatePaymentCommand(
                TENANT,
                source.id(),
                destination.id(),
                new BigDecimal(amount),
                "Invoice 42",
                key,
                MAKER);
    }

    @Test
    void replaysTheSameKeyAndPayloadWithoutCreatingASecondPayment() {
        PaymentOrder first = initiatePayment.execute(command("key-1", "100.00"));
        PaymentOrder replay = initiatePayment.execute(command("key-1", "100.00"));

        assertEquals(first.id(), replay.id());
        assertEquals(1, payments.size());
        assertEquals(1, idempotency.size());
        assertEquals(1, outbox.events().size());
        assertEquals("payment.initiated", outbox.events().get(0).eventType());
    }

    @Test
    void rejectsTheSameKeyWithADifferentPayload() {
        initiatePayment.execute(command("key-2", "100.00"));

        assertThrows(DuplicateIdempotencyKeyException.class,
                () -> initiatePayment.execute(command("key-2", "101.00")));
    }

    @Test
    void enforcesMakerCheckerAndSettlesThroughTheRail() {
        PaymentOrder payment = initiatePayment.execute(command("key-3", "100.00"));
        PaymentId paymentId = payment.id();

        assertThrows(IllegalStateTransitionException.class,
                () -> approvePayment.execute(TENANT, paymentId, MAKER));
        assertThrows(IllegalStateTransitionException.class,
                () -> settlePayment.execute(TENANT, paymentId));

        PaymentOrder approved = approvePayment.execute(TENANT, paymentId, CHECKER);
        assertEquals(PaymentStatus.APPROVED, approved.status());
        assertEquals(CHECKER, approved.approvedBy());

        PaymentOrder settled = settlePayment.execute(TENANT, paymentId);
        assertEquals(PaymentStatus.SETTLED, settled.status());
        assertEquals(1, rail.settlementCount());
        assertEquals(1, entries.size());
        assertEquals(3, outbox.events().size());
        assertEquals(
                List.of("payment.initiated", "payment.approved", "payment.settled"),
                outbox.events().stream().map(event -> event.eventType()).toList());

        assertEquals(new BigDecimal("-100.00"),
                getBalance.execute(TENANT, source.id()).balance().amount());
        assertEquals(new BigDecimal("100.00"),
                getBalance.execute(TENANT, destination.id()).balance().amount());

        assertThrows(IllegalStateTransitionException.class,
                () -> settlePayment.execute(TENANT, paymentId));

        assertEquals(1, metrics.count("segara.payments", "action", "initiated"));
        assertEquals(1, metrics.count("segara.payments", "action", "approved"));
        assertEquals(1, metrics.count("segara.payments", "action", "settled"));
        assertEquals(1, metrics.count("segara.payments.settled"));
        assertEquals(1, metrics.count("segara.journal.posts"));
        assertTrue(metrics.timed("segara.payments.initiate.duration"));
        assertTrue(metrics.timed("segara.journal.post.duration"));
    }

    @Test
    void rejectsAPaymentAndRecordsTheSignal() {
        PaymentOrder payment = initiatePayment.execute(command("key-5", "40.00"));

        PaymentOrder rejected = rejectPayment.execute(TENANT, payment.id(), CHECKER);

        assertEquals(PaymentStatus.REJECTED, rejected.status());
        assertEquals(1, metrics.count("segara.payments", "action", "rejected"));
    }

    @Test
    void recordsTheSettlementJournalAsBalanced() {
        PaymentOrder payment = initiatePayment.execute(command("key-4", "25.50"));
        approvePayment.execute(TENANT, payment.id(), CHECKER);
        settlePayment.execute(TENANT, payment.id());

        var entry = entries.findForAccount(TENANT, source.id()).get(0);
        BigDecimal sum = entry.lines().stream()
                .map(line -> line.amount().amount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertTrue(sum.signum() == 0);
        assertEquals("SIM-" + payment.id(), entry.reference());
    }
}
