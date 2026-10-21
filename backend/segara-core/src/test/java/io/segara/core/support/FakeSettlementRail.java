package io.segara.core.support;

import io.segara.core.port.SettlementRail;
import io.segara.core.port.SettlementReceipt;
import io.segara.domain.payments.PaymentOrder;

public class FakeSettlementRail implements SettlementRail {

    private int settlementCount;

    @Override
    public SettlementReceipt settle(PaymentOrder payment) {
        settlementCount++;
        return new SettlementReceipt("SIM-" + payment.id());
    }

    public int settlementCount() {
        return settlementCount;
    }
}
