package io.segara.app.web;

import io.segara.app.web.dto.StatementResponse;
import io.segara.core.usecase.reconciliation.GetStatement;
import io.segara.core.usecase.reconciliation.ImportStatement;
import io.segara.core.usecase.reconciliation.ImportStatementCommand;
import io.segara.core.usecase.reconciliation.ListStatements;
import io.segara.domain.common.AccountId;
import io.segara.domain.common.StatementId;
import io.segara.domain.common.TenantId;
import io.segara.domain.reconciliation.statement.BankStatement;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v1/statements")
public class StatementController {

    private final ImportStatement importStatement;
    private final GetStatement getStatement;
    private final ListStatements listStatements;
    private final RequestIdentityResolver identity;

    public StatementController(
            ImportStatement importStatement,
            GetStatement getStatement,
            ListStatements listStatements,
            RequestIdentityResolver identity) {
        this.importStatement = importStatement;
        this.getStatement = getStatement;
        this.listStatements = listStatements;
        this.identity = identity;
    }

    @PostMapping(
            path = "/import",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('MAKER', 'ADMIN')")
    public StatementResponse importCsv(
            @RequestParam("file") MultipartFile file,
            @RequestParam("accountId") UUID accountId,
            @RequestParam(value = "openingBalance", required = false) BigDecimal openingBalance,
            @RequestParam(value = "periodStart", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodStart,
            @RequestParam(value = "periodEnd", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodEnd) {
        TenantId tenantId = identity.tenantId();
        BankStatement statement = importStatement.execute(new ImportStatementCommand(
                tenantId,
                new AccountId(accountId),
                openingBalance,
                periodStart,
                periodEnd,
                file.getOriginalFilename(),
                contentOf(file)));
        return StatementResponse.from(statement);
    }

    @GetMapping
    public List<StatementResponse> list() {
        return listStatements.execute(identity.tenantId()).stream()
                .map(StatementResponse::from)
                .toList();
    }

    @GetMapping("/{statementId}")
    public StatementResponse get(@PathVariable String statementId) {
        return StatementResponse.from(getStatement.execute(
                identity.tenantId(), StatementId.of(statementId)));
    }

    private static byte[] contentOf(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException ex) {
            throw new IllegalStateException("could not read uploaded statement file", ex);
        }
    }
}
