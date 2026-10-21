package io.segara.core.usecase.payment;

import io.segara.domain.common.AccountId;
import io.segara.domain.common.TenantId;
import io.segara.domain.common.UserId;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RequestFingerprintTest {

    private static final TenantId TENANT =
            TenantId.of("00000000-0000-0000-0000-000000000001");
    private static final AccountId SOURCE =
            AccountId.of("00000000-0000-0000-0000-000000000010");
    private static final AccountId DESTINATION =
            AccountId.of("00000000-0000-0000-0000-000000000020");
    private static final UserId MAKER =
            UserId.of("00000000-0000-0000-0000-000000000030");
    private static final BigDecimal AMOUNT = new BigDecimal("100.00");

    private static String fingerprint(
            TenantId tenantId,
            String key,
            AccountId source,
            AccountId destination,
            BigDecimal amount,
            String reference,
            UserId user) {
        return RequestFingerprint.of(
                tenantId, key, source, destination, amount, reference, user);
    }

    private static String baseline() {
        return fingerprint(TENANT, "idem-1", SOURCE, DESTINATION, AMOUNT, "Invoice 42", MAKER);
    }

    @Test
    void isDeterministicForTheSameRequest() {
        assertEquals(baseline(), baseline());
    }

    @Test
    void producesASha256HexDigest() {
        String hash = baseline();

        assertEquals(64, hash.length());
        assertTrue(hash.matches("[0-9a-f]{64}"));
    }

    @Test
    void normalizesAmountScale() {
        assertEquals(
                fingerprint(TENANT, "idem-1", SOURCE, DESTINATION,
                        new BigDecimal("100.0"), "Invoice 42", MAKER),
                baseline());
        assertEquals(
                fingerprint(TENANT, "idem-1", SOURCE, DESTINATION,
                        new BigDecimal("100.00"), "Invoice 42", MAKER),
                baseline());
    }

    @Test
    void treatsNullAndBlankReferencesAsTheSameRequest() {
        String withNull = fingerprint(
                TENANT, "idem-1", SOURCE, DESTINATION, AMOUNT, null, MAKER);

        assertEquals(withNull,
                fingerprint(TENANT, "idem-1", SOURCE, DESTINATION, AMOUNT, "", MAKER));
        assertEquals(withNull,
                fingerprint(TENANT, "idem-1", SOURCE, DESTINATION, AMOUNT, "   ", MAKER));
        assertNotEquals(withNull, baseline());
    }

    @Test
    void trimsReferences() {
        assertEquals(baseline(),
                fingerprint(TENANT, "idem-1", SOURCE, DESTINATION, AMOUNT,
                        "  Invoice 42  ", MAKER));
    }

    @Test
    void changesWhenAnyFieldChanges() {
        String baseline = baseline();

        assertNotEquals(baseline, fingerprint(
                TenantId.random(), "idem-1", SOURCE, DESTINATION, AMOUNT, "Invoice 42", MAKER));
        assertNotEquals(baseline, fingerprint(
                TENANT, "idem-2", SOURCE, DESTINATION, AMOUNT, "Invoice 42", MAKER));
        assertNotEquals(baseline, fingerprint(
                TENANT, "idem-1", AccountId.random(), DESTINATION, AMOUNT, "Invoice 42", MAKER));
        assertNotEquals(baseline, fingerprint(
                TENANT, "idem-1", SOURCE, AccountId.random(), AMOUNT, "Invoice 42", MAKER));
        assertNotEquals(baseline, fingerprint(
                TENANT, "idem-1", SOURCE, DESTINATION, new BigDecimal("100.01"),
                "Invoice 42", MAKER));
        assertNotEquals(baseline, fingerprint(
                TENANT, "idem-1", SOURCE, DESTINATION, AMOUNT, "Invoice 43", MAKER));
        assertNotEquals(baseline, fingerprint(
                TENANT, "idem-1", SOURCE, DESTINATION, AMOUNT, "Invoice 42", UserId.random()));
    }

    @Test
    void distinguishesSourceAndDestinationOrdering() {
        assertNotEquals(
                fingerprint(TENANT, "idem-1", SOURCE, DESTINATION, AMOUNT, "Invoice 42", MAKER),
                fingerprint(TENANT, "idem-1", DESTINATION, SOURCE, AMOUNT, "Invoice 42", MAKER));
    }

    @Test
    void distinguishesAmountSigns() {
        assertNotEquals(
                fingerprint(TENANT, "idem-1", SOURCE, DESTINATION,
                        new BigDecimal("100.00"), "Invoice 42", MAKER),
                fingerprint(TENANT, "idem-1", SOURCE, DESTINATION,
                        new BigDecimal("-100.00"), "Invoice 42", MAKER));
    }
}
