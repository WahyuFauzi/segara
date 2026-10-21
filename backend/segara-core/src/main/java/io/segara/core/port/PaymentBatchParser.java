package io.segara.core.port;

/**
 * Inbound port for payment-batch file formats. The MVP adapter parses the
 * canonical CSV layout; other formats can be added behind the same seam.
 */
@FunctionalInterface
public interface PaymentBatchParser {

    ParsedPaymentBatch parse(byte[] content);
}
