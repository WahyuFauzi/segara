package io.segara.domain.ledger;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AccountTypeTest {

    @Test
    void mapsEveryTypeToItsNormalBalance() {
        assertEquals(NormalBalance.DEBIT, AccountType.ASSET.normalBalance());
        assertEquals(NormalBalance.CREDIT, AccountType.LIABILITY.normalBalance());
        assertEquals(NormalBalance.CREDIT, AccountType.EQUITY.normalBalance());
        assertEquals(NormalBalance.CREDIT, AccountType.REVENUE.normalBalance());
        assertEquals(NormalBalance.DEBIT, AccountType.EXPENSE.normalBalance());
    }

    @Test
    void reportsDebitNormalTypes() {
        assertTrue(AccountType.ASSET.isDebitNormal());
        assertTrue(AccountType.EXPENSE.isDebitNormal());
        assertFalse(AccountType.LIABILITY.isDebitNormal());
        assertFalse(AccountType.EQUITY.isDebitNormal());
        assertFalse(AccountType.REVENUE.isDebitNormal());
    }

    @Test
    void coversBothBalanceDirections() {
        assertTrue(Arrays.stream(AccountType.values())
                .anyMatch(AccountType::isDebitNormal));
        assertTrue(Arrays.stream(AccountType.values())
                .anyMatch(type -> !type.isDebitNormal()));
    }
}
