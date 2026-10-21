package io.segara.core.port;

import io.segara.domain.payments.PaymentOrder;

/**
 * External settlement seam. The MVP adapter simulates settlement; production
 * adapters would call a bank or payment network.
 */
public interface SettlementRail {

    SettlementReceipt settle(PaymentOrder payment);
}
