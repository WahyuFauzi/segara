package io.segara.domain.money;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MoneyTest {

    @Test
    void addsAmountsWithTheAssetScale() {
        Money first = Money.of("10.50", Asset.USD);
        Money second = Money.of("2.25", Asset.USD);

        Money sum = first.add(second);

        assertEquals(new BigDecimal("12.75"), sum.amount());
        assertEquals(Asset.USD, sum.asset());
    }

    @Test
    void rejectsAmountsThatOverflowTheAssetScale() {
        assertThrows(IllegalArgumentException.class,
                () -> Money.of(new BigDecimal("1.005"), Asset.USD));
    }

    @Test
    void allowsTrailingZeroesBeyondTheAssetScale() {
        Money money = Money.of(new BigDecimal("1.500"), Asset.USD);

        assertEquals(new BigDecimal("1.50"), money.amount());
    }

    @Test
    void rejectsAssetMismatchOnArithmetic() {
        Money usd = Money.of("1.00", Asset.USD);
        Money eur = Money.of("1.00", Asset.EUR);

        assertThrows(IllegalArgumentException.class, () -> usd.add(eur));
        assertThrows(IllegalArgumentException.class, () -> usd.compareTo(eur));
    }

    @Test
    void supportsZeroNegateAndComparison() {
        Money zero = Money.zero(Asset.IDR);
        Money ten = Money.of("10", Asset.IDR);

        assertTrue(zero.isZero());
        assertFalse(ten.isZero());
        assertTrue(ten.isPositive());
        assertEquals(Money.of("-10", Asset.IDR), ten.negate());
        assertTrue(zero.compareTo(ten) < 0);
    }

    @Test
    void rejectsInvalidAssets() {
        assertThrows(IllegalArgumentException.class, () -> Asset.of("US", 2));
        assertThrows(IllegalArgumentException.class, () -> Asset.of("USD", -1));
        assertThrows(IllegalArgumentException.class, () -> Asset.of("USD", 9));
    }
}
