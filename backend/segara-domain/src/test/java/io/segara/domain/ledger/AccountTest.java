package io.segara.domain.ledger;

import io.segara.domain.common.AccountId;
import io.segara.domain.common.TenantId;
import io.segara.domain.money.Asset;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AccountTest {

    private static final TenantId TENANT = TenantId.random();
    private static final Instant CREATED_AT = Instant.parse("2026-10-19T00:00:00Z");

    @Test
    void openAssignsAnIdAndCopiesItsFields() {
        Account account = Account.open(
                TENANT, "Operating cash", AccountType.ASSET, Asset.USD, CREATED_AT);

        assertNotNull(account.id());
        assertEquals(TENANT, account.tenantId());
        assertEquals("Operating cash", account.name());
        assertEquals(AccountType.ASSET, account.type());
        assertEquals(Asset.USD, account.asset());
        assertEquals(CREATED_AT, account.createdAt());
    }

    @Test
    void restoreKeepsTheSuppliedIdentity() {
        AccountId id = AccountId.random();

        Account account = Account.restore(
                id, TENANT, "Revenue", AccountType.REVENUE, Asset.EUR, CREATED_AT);

        assertEquals(id, account.id());
        assertEquals(AccountType.REVENUE, account.type());
        assertEquals(Asset.EUR, account.asset());
    }

    @Test
    void trimsTheAccountName() {
        Account account = Account.open(
                TENANT, "  Payroll cash  ", AccountType.ASSET, Asset.USD, CREATED_AT);

        assertEquals("Payroll cash", account.name());
    }

    @Test
    void rejectsBlankNames() {
        assertThrows(IllegalArgumentException.class, () -> Account.open(
                TENANT, "   ", AccountType.ASSET, Asset.USD, CREATED_AT));
        assertThrows(IllegalArgumentException.class, () -> Account.open(
                TENANT, null, AccountType.ASSET, Asset.USD, CREATED_AT));
    }

    @Test
    void requiresEveryMandatoryField() {
        assertThrows(NullPointerException.class, () -> Account.restore(
                null, TENANT, "Cash", AccountType.ASSET, Asset.USD, CREATED_AT));
        assertThrows(NullPointerException.class, () -> Account.restore(
                AccountId.random(), null, "Cash", AccountType.ASSET, Asset.USD, CREATED_AT));
        assertThrows(NullPointerException.class, () -> Account.restore(
                AccountId.random(), TENANT, "Cash", null, Asset.USD, CREATED_AT));
        assertThrows(NullPointerException.class, () -> Account.restore(
                AccountId.random(), TENANT, "Cash", AccountType.ASSET, null, CREATED_AT));
        assertThrows(NullPointerException.class, () -> Account.restore(
                AccountId.random(), TENANT, "Cash", AccountType.ASSET, Asset.USD, null));
    }
}
