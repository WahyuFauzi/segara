package io.segara.domain.money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Immutable monetary amount with an asset-specific scale.
 *
 * <p>Floating point types are intentionally avoided. The amount is normalised to the
 * asset's declared scale, and values that would require rounding are rejected.
 */
public final class Money implements Comparable<Money> {

    private final BigDecimal amount;
    private final Asset asset;

    private Money(BigDecimal amount, Asset asset) {
        Objects.requireNonNull(amount, "amount");
        this.asset = Objects.requireNonNull(asset, "asset");
        try {
            this.amount = amount.setScale(asset.scale(), RoundingMode.UNNECESSARY);
        } catch (ArithmeticException ex) {
            throw new IllegalArgumentException(
                    "amount " + amount.toPlainString() + " has more than " + asset.scale()
                            + " decimal places for " + asset.code(), ex);
        }
    }

    public static Money of(BigDecimal amount, Asset asset) {
        return new Money(amount, asset);
    }

    public static Money of(String amount, Asset asset) {
        return new Money(new BigDecimal(amount), asset);
    }

    public static Money zero(Asset asset) {
        return new Money(BigDecimal.ZERO, asset);
    }

    public Money add(Money other) {
        requireSameAsset(other);
        return new Money(amount.add(other.amount), asset);
    }

    public Money subtract(Money other) {
        requireSameAsset(other);
        return new Money(amount.subtract(other.amount), asset);
    }

    public Money negate() {
        return new Money(amount.negate(), asset);
    }

    public Money abs() {
        return amount.signum() < 0 ? negate() : this;
    }

    public boolean isZero() {
        return amount.signum() == 0;
    }

    public boolean isPositive() {
        return amount.signum() > 0;
    }

    public boolean isNegative() {
        return amount.signum() < 0;
    }

    public BigDecimal amount() {
        return amount;
    }

    public Asset asset() {
        return asset;
    }

    private void requireSameAsset(Money other) {
        Objects.requireNonNull(other, "other");
        if (!asset.equals(other.asset)) {
            throw new IllegalArgumentException(
                    "asset mismatch: " + asset.code() + " vs " + other.asset.code());
        }
    }

    @Override
    public int compareTo(Money other) {
        requireSameAsset(other);
        return amount.compareTo(other.amount);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Money money)) {
            return false;
        }
        return asset.equals(money.asset) && amount.compareTo(money.amount) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(asset, amount.stripTrailingZeros());
    }

    @Override
    public String toString() {
        return amount.toPlainString() + " " + asset.code();
    }
}
