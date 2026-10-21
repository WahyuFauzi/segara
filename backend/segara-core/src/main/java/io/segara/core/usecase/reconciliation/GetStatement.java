package io.segara.core.usecase.reconciliation;

import io.segara.core.port.StatementRepository;
import io.segara.domain.common.StatementId;
import io.segara.domain.common.TenantId;
import io.segara.domain.exceptions.NotFoundException;
import io.segara.domain.reconciliation.statement.BankStatement;

import java.util.Objects;

public class GetStatement {

    private final StatementRepository statements;

    public GetStatement(StatementRepository statements) {
        this.statements = Objects.requireNonNull(statements, "statement repository");
    }

    public BankStatement execute(TenantId tenantId, StatementId statementId) {
        return statements.findById(tenantId, statementId)
                .orElseThrow(() -> NotFoundException.of("statement", statementId));
    }
}
