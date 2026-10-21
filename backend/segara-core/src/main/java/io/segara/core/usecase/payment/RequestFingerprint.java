package io.segara.core.usecase.payment;

import io.segara.domain.common.AccountId;
import io.segara.domain.common.TenantId;
import io.segara.domain.common.UserId;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Deterministic hash of a payment request. Used to tell a safe idempotent
 * replay from a conflicting reuse of the same key.
 */
final class RequestFingerprint {

    private RequestFingerprint() {
    }

    static String of(
            TenantId tenantId,
            String idempotencyKey,
            AccountId sourceAccountId,
            AccountId destinationAccountId,
            BigDecimal amount,
            String reference,
            UserId initiatedBy) {
        String canonical = String.join("|",
                tenantId.toString(),
                idempotencyKey,
                sourceAccountId.toString(),
                destinationAccountId.toString(),
                amount.stripTrailingZeros().toPlainString(),
                reference == null ? "" : reference.trim(),
                initiatedBy.toString());

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        }
    }
}
