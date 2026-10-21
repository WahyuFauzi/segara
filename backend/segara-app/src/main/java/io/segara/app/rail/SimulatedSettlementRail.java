package io.segara.app.rail;

import io.segara.core.port.SettlementRail;
import io.segara.core.port.SettlementReceipt;
import io.segara.domain.exceptions.IllegalStateTransitionException;
import io.segara.domain.payments.PaymentOrder;
import io.segara.domain.payments.PaymentStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * MVP settlement adapter. It immediately "settles" approved payments and
 * returns a synthetic rail reference. No real money moves.
 */
@Component
public class SimulatedSettlementRail implements SettlementRail {

    private static final Logger log = LoggerFactory.getLogger(SimulatedSettlementRail.class);

    @Override
    public SettlementReceipt settle(PaymentOrder payment) {
        if (payment.status() != PaymentStatus.APPROVED) {
            throw new IllegalStateTransitionException(
                    "simulated rail only settles approved payments, got " + payment.status());
        }
        String reference = "SIM-" + payment.id();
        log.info("Simulated settlement {} for payment {} amount {}",
                reference, payment.id(), payment.amount());
        return new SettlementReceipt(reference);
    }
}
