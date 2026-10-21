package io.segara.core.usecase;

import io.segara.core.usecase.auth.CreateUserCommand;
import io.segara.core.usecase.auth.LoginCommand;
import io.segara.core.usecase.ledger.OpenAccountCommand;
import io.segara.core.usecase.ledger.PostJournalEntryCommand;
import io.segara.core.usecase.ledger.PostingLine;
import io.segara.core.usecase.payment.InitiatePaymentCommand;
import io.segara.core.usecase.payment.batch.ImportPaymentBatchCommand;
import io.segara.core.usecase.reconciliation.ImportStatementCommand;
import io.segara.domain.common.AccountId;
import io.segara.domain.common.TenantId;
import io.segara.domain.common.UserId;
import io.segara.domain.identity.Role;
import io.segara.domain.ledger.AccountType;
import io.segara.domain.money.Asset;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Validation contracts of the command records that guard the use-case entry
 * points. A command either never exists in an invalid state or carries the
 * defaults the use cases rely on.
 */
class CommandValidationTest {

    private static final TenantId TENANT = TenantId.random();
    private static final AccountId ACCOUNT = AccountId.random();
    private static final UserId USER = UserId.random();

    private static InitiatePaymentCommand initiate(String idempotencyKey) {
        return new InitiatePaymentCommand(
                TENANT,
                ACCOUNT,
                AccountId.random(),
                new BigDecimal("10.00"),
                "ref",
                idempotencyKey,
                USER);
    }

    @Test
    void initiatePaymentRejectsBlankIdempotencyKeys() {
        assertThrows(IllegalArgumentException.class, () -> initiate(null));
        assertThrows(IllegalArgumentException.class, () -> initiate(""));
        assertThrows(IllegalArgumentException.class, () -> initiate("   "));
        assertEquals("key-1", initiate("key-1").idempotencyKey());
    }

    @Test
    void initiatePaymentRequiresEveryMandatoryField() {
        assertThrows(NullPointerException.class, () -> new InitiatePaymentCommand(
                null, ACCOUNT, AccountId.random(), BigDecimal.ONE, null, "k", USER));
        assertThrows(NullPointerException.class, () -> new InitiatePaymentCommand(
                TENANT, null, AccountId.random(), BigDecimal.ONE, null, "k", USER));
        assertThrows(NullPointerException.class, () -> new InitiatePaymentCommand(
                TENANT, ACCOUNT, null, BigDecimal.ONE, null, "k", USER));
        assertThrows(NullPointerException.class, () -> new InitiatePaymentCommand(
                TENANT, ACCOUNT, AccountId.random(), null, null, "k", USER));
        assertThrows(NullPointerException.class, () -> new InitiatePaymentCommand(
                TENANT, ACCOUNT, AccountId.random(), BigDecimal.ONE, null, "k", null));
    }

    @Test
    void openAccountRequiresEveryField() {
        assertEquals(AccountType.ASSET, new OpenAccountCommand(
                TENANT, "Cash", AccountType.ASSET, Asset.USD).type());

        assertThrows(NullPointerException.class, () -> new OpenAccountCommand(
                null, "Cash", AccountType.ASSET, Asset.USD));
        assertThrows(NullPointerException.class, () -> new OpenAccountCommand(
                TENANT, null, AccountType.ASSET, Asset.USD));
        assertThrows(NullPointerException.class, () -> new OpenAccountCommand(
                TENANT, "Cash", null, Asset.USD));
        assertThrows(NullPointerException.class, () -> new OpenAccountCommand(
                TENANT, "Cash", AccountType.ASSET, null));
    }

    @Test
    void postJournalEntryCopiesItsLines() {
        List<PostingLine> lines = new ArrayList<>();
        lines.add(new PostingLine(ACCOUNT, BigDecimal.ONE));
        lines.add(new PostingLine(AccountId.random(), BigDecimal.ONE.negate()));

        PostJournalEntryCommand command = new PostJournalEntryCommand(
                TENANT, "Opening", "OB-1", lines);
        lines.clear();

        assertEquals(2, command.lines().size());
        assertThrows(UnsupportedOperationException.class,
                () -> command.lines().add(new PostingLine(ACCOUNT, BigDecimal.ONE)));
    }

    @Test
    void postJournalEntryRequiresMandatoryFields() {
        assertThrows(NullPointerException.class, () -> new PostJournalEntryCommand(
                null, "Opening", null, List.of()));
        assertThrows(NullPointerException.class, () -> new PostJournalEntryCommand(
                TENANT, null, null, List.of()));
        assertThrows(NullPointerException.class, () -> new PostJournalEntryCommand(
                TENANT, "Opening", null, null));
    }

    @Test
    void importStatementDefaultsOpeningBalanceToZero() {
        ImportStatementCommand command = new ImportStatementCommand(
                TENANT,
                ACCOUNT,
                null,
                null,
                null,
                "statement.csv",
                "date,reference,amount,description".getBytes(StandardCharsets.UTF_8));

        assertEquals(BigDecimal.ZERO, command.openingBalance());
    }

    @Test
    void importStatementRejectsEmptyContentAndHalfASuppliedPeriod() {
        LocalDate start = LocalDate.parse("2026-10-01");

        assertThrows(NullPointerException.class, () -> new ImportStatementCommand(
                null, ACCOUNT, null, null, null, "s.csv", new byte[]{1}));
        assertThrows(NullPointerException.class, () -> new ImportStatementCommand(
                TENANT, null, null, null, null, "s.csv", new byte[]{1}));
        assertThrows(NullPointerException.class, () -> new ImportStatementCommand(
                TENANT, ACCOUNT, null, null, null, "s.csv", null));
        assertThrows(IllegalArgumentException.class, () -> new ImportStatementCommand(
                TENANT, ACCOUNT, null, null, null, "s.csv", new byte[0]));
        assertThrows(IllegalArgumentException.class, () -> new ImportStatementCommand(
                TENANT, ACCOUNT, null, start, null, "s.csv", new byte[]{1}));
        assertThrows(IllegalArgumentException.class, () -> new ImportStatementCommand(
                TENANT, ACCOUNT, null, null, start, "s.csv", new byte[]{1}));
    }

    @Test
    void importPaymentBatchCleansAndValidatesItsFileMetadata() {
        ImportPaymentBatchCommand command = new ImportPaymentBatchCommand(
                TENANT, ACCOUNT, "  payments.csv  ", USER, new byte[]{1});

        assertEquals("payments.csv", command.fileName());

        assertThrows(NullPointerException.class, () -> new ImportPaymentBatchCommand(
                null, ACCOUNT, "p.csv", USER, new byte[]{1}));
        assertThrows(NullPointerException.class, () -> new ImportPaymentBatchCommand(
                TENANT, null, "p.csv", USER, new byte[]{1}));
        assertThrows(NullPointerException.class, () -> new ImportPaymentBatchCommand(
                TENANT, ACCOUNT, "p.csv", null, new byte[]{1}));
        assertThrows(NullPointerException.class, () -> new ImportPaymentBatchCommand(
                TENANT, ACCOUNT, "p.csv", USER, null));
        assertThrows(IllegalArgumentException.class, () -> new ImportPaymentBatchCommand(
                TENANT, ACCOUNT, "p.csv", USER, new byte[0]));
        assertThrows(IllegalArgumentException.class, () -> new ImportPaymentBatchCommand(
                TENANT, ACCOUNT, null, USER, new byte[]{1}));
        assertThrows(IllegalArgumentException.class, () -> new ImportPaymentBatchCommand(
                TENANT, ACCOUNT, "   ", USER, new byte[]{1}));
    }

    @Test
    void userCommandsArePlainCarriers() {
        CreateUserCommand create = new CreateUserCommand(
                TENANT, "maker", "secret-password", Role.MAKER);
        LoginCommand login = new LoginCommand("maker", "secret-password");

        assertEquals("maker", create.username());
        assertEquals(Role.MAKER, create.role());
        assertEquals("maker", login.username());
        assertEquals("secret-password", login.password());
    }
}
