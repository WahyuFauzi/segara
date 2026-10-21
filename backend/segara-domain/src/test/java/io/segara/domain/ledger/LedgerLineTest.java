package io.segara.domain.ledger;

import io.segara.domain.common.AccountId;
import io.segara.domain.money.Asset;
import io.segara.domain.money.Money;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LedgerLineTest {

    private static final AccountId ACCOUNT = AccountId.random();

    @Test
    void treatsPositiveAmountsAsDebits() {
        LedgerLine line = new LedgerLine(ACCOUNT, Money.of("10.00", Asset.USD));

        assertTrue(line.isDebit());
        assertFalse(line.isCredit());
        assertEquals(new BigDecimal("10.00"), line.amount().amount());
    }

    @Test
    void treatsNegativeAmountsAsCredits() {
        LedgerLine line = new LedgerLine(ACCOUNT, Money.of("-10.00", Asset.USD));

        assertTrue(line.isCredit());
        assertFalse(line.isDebit());
    }

    @Test
    void rejectsZeroAmounts() {
        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> new LedgerLine(ACCOUNT, Money.zero(Asset.USD)));

        assertEquals("ledger line amount must not be zero", error.getMessage());
    }

    @Test
    void requiresAccountAndAmount() {
        assertThrows(NullPointerException.class,
                () -> new LedgerLine(null, Money.of("1.00", Asset.USD)));
        assertThrows(NullPointerException.class,
                () -> new LedgerLine(ACCOUNT, null));
    }

    @Test
    void comparesByAccountAndAmount() {
        Money amount = Money.of("5.00", Asset.USD);

        assertEquals(new LedgerLine(ACCOUNT, amount), new LedgerLine(ACCOUNT, amount));
        assertEquals(
                new LedgerLine(ACCOUNT, amount).hashCode(),
                new LedgerLine(ACCOUNT, amount).hashCode());
    }
}
