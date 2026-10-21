package io.segara.core.support;

import io.segara.core.port.StatementRepository;
import io.segara.domain.common.AccountId;
import io.segara.domain.common.StatementId;
import io.segara.domain.common.TenantId;
import io.segara.domain.reconciliation.statement.BankStatement;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryStatementRepository implements StatementRepository {

    private final Map<StatementId, BankStatement> statements = new LinkedHashMap<>();

    @Override
    public BankStatement save(BankStatement statement) {
        statements.put(statement.id(), statement);
        return statement;
    }

    @Override
    public Optional<BankStatement> findById(TenantId tenantId, StatementId statementId) {
        return Optional.ofNullable(statements.get(statementId))
                .filter(statement -> statement.tenantId().equals(tenantId));
    }

    @Override
    public Optional<BankStatement> findByAccountAndPeriod(
            TenantId tenantId,
            AccountId accountId,
            LocalDate periodStart,
            LocalDate periodEnd) {
        BankStatement found = null;
        for (BankStatement statement : statements.values()) {
            if (statement.tenantId().equals(tenantId)
                    && statement.accountId().equals(accountId)
                    && statement.periodStart().equals(periodStart)
                    && statement.periodEnd().equals(periodEnd)) {
                found = statement;
            }
        }
        return Optional.ofNullable(found);
    }

    @Override
    public List<BankStatement> findAll(TenantId tenantId) {
        List<BankStatement> result = new ArrayList<>();
        for (BankStatement statement : statements.values()) {
            if (statement.tenantId().equals(tenantId)) {
                result.add(statement);
            }
        }
        return List.copyOf(result);
    }

    public int size() {
        return statements.size();
    }
}
