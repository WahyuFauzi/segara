package io.segara.domain.money;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AssetTest {

    @Test
    void normalizesCodesToUppercaseAndTrimsWhitespace() {
        Asset asset = new Asset("  usd  ", 2);

        assertEquals("USD", asset.code());
        assertEquals(2, asset.scale());
        assertEquals(Asset.USD, asset);
    }

    @Test
    void acceptsLettersAndDigitsBetweenThreeAndSixteenCharacters() {
        assertEquals("USDC", Asset.of("USDC", 6).code());
        assertEquals("X123456789012345", Asset.of("X123456789012345", 8).code());
    }

    @Test
    void rejectsInvalidCodes() {
        assertThrows(IllegalArgumentException.class, () -> new Asset("US", 2));
        assertThrows(IllegalArgumentException.class, () -> new Asset("US$", 2));
        assertThrows(IllegalArgumentException.class, () -> new Asset("U S D", 2));
        assertThrows(IllegalArgumentException.class,
                () -> new Asset("ABCDEFGHIJKLMNOPQ", 2));
        assertThrows(NullPointerException.class, () -> new Asset(null, 2));
    }

    @Test
    void acceptsScaleFromZeroToEight() {
        assertEquals(0, Asset.of("IDR", 0).scale());
        assertEquals(8, Asset.of("BTC", 8).scale());
    }

    @Test
    void rejectsScalesOutsideTheSupportedRange() {
        assertThrows(IllegalArgumentException.class, () -> new Asset("USD", -1));
        assertThrows(IllegalArgumentException.class, () -> new Asset("USD", 9));
    }

    @Test
    void equalityIncludesTheScale() {
        assertEquals(Asset.USD, Asset.of("USD", 2));
        assertNotEquals(Asset.USD, Asset.of("USD", 0));
        assertNotEquals(Asset.USD, Asset.EUR);
        assertEquals(new Asset("USD", 2).hashCode(), Asset.USD.hashCode());
        assertTrue(Asset.USD.equals(Asset.USD));
        assertNotEquals(Asset.USD, "USD");
    }

    @Test
    void rendersCodeAndScale() {
        assertEquals("USD(2)", Asset.USD.toString());
        assertEquals("JPY(0)", Asset.JPY.toString());
    }
}
