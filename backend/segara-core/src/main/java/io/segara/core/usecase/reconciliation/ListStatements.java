package io.segara.core.usecase.reconciliation;

import io.segara.core.port.StatementRepository;
import io.segara.domain.common.TenantId;
import io.segara.domain.reconciliation.statement.BankStatement;

import java.util.List;
import java.util.Objects;

public class ListStatements {

    private final StatementRepository statements;

    public ListStatements(StatementRepository statements) {
        this.statements = Objects.requireNonNull(statements, "statement repository");
    }

    public List<BankStatement> execute(TenantId tenantId) {
        return statements.findAll(tenantId);
    }
}
