package io.segara.core.usecase.ledger;

import io.segara.domain.common.AccountId;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PostingLineTest {

    private static final AccountId ACCOUNT = AccountId.random();

    @Test
    void carriesAccountAndSignedAmount() {
        PostingLine debit = new PostingLine(ACCOUNT, new BigDecimal("10.00"));
        PostingLine credit = new PostingLine(ACCOUNT, new BigDecimal("-10.00"));

        assertEquals(ACCOUNT, debit.accountId());
        assertEquals(new BigDecimal("10.00"), debit.amount());
        assertEquals(new BigDecimal("-10.00"), credit.amount());
    }

    @Test
    void allowsZeroForLaterBalanceValidation() {
        PostingLine zero = new PostingLine(ACCOUNT, BigDecimal.ZERO);

        assertEquals(BigDecimal.ZERO, zero.amount());
    }

    @Test
    void requiresAccountAndAmount() {
        assertThrows(NullPointerException.class,
                () -> new PostingLine(null, BigDecimal.ONE));
        assertThrows(NullPointerException.class,
                () -> new PostingLine(ACCOUNT, null));
    }

    @Test
    void comparesByAccountAndAmount() {
        assertEquals(
                new PostingLine(ACCOUNT, new BigDecimal("1.00")),
                new PostingLine(ACCOUNT, new BigDecimal("1.00")));
        assertEquals(
                new PostingLine(ACCOUNT, new BigDecimal("1.00")).hashCode(),
                new PostingLine(ACCOUNT, new BigDecimal("1.00")).hashCode());
    }
}
