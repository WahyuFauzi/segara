package io.segara.domain.money;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * A currency or token with a fixed decimal scale.
 */
public final class Asset {

    private static final Pattern CODE_PATTERN = Pattern.compile("[A-Z0-9]{3,16}");

    public static final Asset USD = new Asset("USD", 2);
    public static final Asset EUR = new Asset("EUR", 2);
    public static final Asset GBP = new Asset("GBP", 2);
    public static final Asset IDR = new Asset("IDR", 0);
    public static final Asset JPY = new Asset("JPY", 0);

    private final String code;
    private final int scale;

    public Asset(String code, int scale) {
        Objects.requireNonNull(code, "asset code");
        String normalized = code.trim().toUpperCase(Locale.ROOT);
        if (!CODE_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException(
                    "asset code must be 3-16 uppercase letters or digits: " + code);
        }
        if (scale < 0 || scale > 8) {
            throw new IllegalArgumentException("asset scale must be between 0 and 8: " + scale);
        }
        this.code = normalized;
        this.scale = scale;
    }

    public static Asset of(String code, int scale) {
        return new Asset(code, scale);
    }

    public String code() {
        return code;
    }

    public int scale() {
        return scale;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Asset asset)) {
            return false;
        }
        return scale == asset.scale && code.equals(asset.code);
    }

    @Override
    public int hashCode() {
        return Objects.hash(code, scale);
    }

    @Override
    public String toString() {
        return code + "(" + scale + ")";
    }
}
