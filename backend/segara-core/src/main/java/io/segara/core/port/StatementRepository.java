package io.segara.core.port;

import io.segara.domain.common.AccountId;
import io.segara.domain.common.StatementId;
import io.segara.domain.common.TenantId;
import io.segara.domain.reconciliation.statement.BankStatement;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface StatementRepository {

    BankStatement save(BankStatement statement);

    Optional<BankStatement> findById(TenantId tenantId, StatementId statementId);

    /**
     * Latest statement for an account whose period exactly matches the given
     * period. Used when a reconciliation is requested by account/period rather
     * than by statement id.
     */
    Optional<BankStatement> findByAccountAndPeriod(
            TenantId tenantId,
            AccountId accountId,
            LocalDate periodStart,
            LocalDate periodEnd);

    List<BankStatement> findAll(TenantId tenantId);
}
