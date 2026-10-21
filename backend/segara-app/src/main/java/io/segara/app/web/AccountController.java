package io.segara.app.web;

import io.segara.app.web.dto.AccountResponse;
import io.segara.app.web.dto.BalanceResponse;
import io.segara.app.web.dto.JournalEntryResponse;
import io.segara.core.usecase.ledger.GetAccount;
import io.segara.core.usecase.ledger.GetAccountBalance;
import io.segara.core.usecase.ledger.ListAccountEntries;
import io.segara.core.usecase.ledger.ListAccounts;
import io.segara.core.usecase.ledger.OpenAccount;
import io.segara.core.usecase.ledger.OpenAccountCommand;
import io.segara.domain.common.AccountId;
import io.segara.domain.common.TenantId;
import io.segara.domain.ledger.Account;
import io.segara.domain.ledger.AccountType;
import io.segara.domain.money.Asset;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/v1/accounts")
public class AccountController {

    private final OpenAccount openAccount;
    private final GetAccount getAccount;
    private final ListAccounts listAccounts;
    private final GetAccountBalance getAccountBalance;
    private final ListAccountEntries listAccountEntries;
    private final RequestIdentityResolver identity;

    public AccountController(
            OpenAccount openAccount,
            GetAccount getAccount,
            ListAccounts listAccounts,
            GetAccountBalance getAccountBalance,
            ListAccountEntries listAccountEntries,
            RequestIdentityResolver identity) {
        this.openAccount = openAccount;
        this.getAccount = getAccount;
        this.listAccounts = listAccounts;
        this.getAccountBalance = getAccountBalance;
        this.listAccountEntries = listAccountEntries;
        this.identity = identity;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public AccountResponse open(@Valid @RequestBody OpenAccountRequest request) {
        TenantId tenantId = identity.tenantId();
        Account account = openAccount.execute(new OpenAccountCommand(
                tenantId,
                request.name(),
                request.type(),
                Asset.of(request.assetCode(), request.assetScale())));
        return AccountResponse.from(account);
    }

    @GetMapping
    public List<AccountResponse> list() {
        return listAccounts.execute(identity.tenantId()).stream()
                .map(AccountResponse::from)
                .toList();
    }

    @GetMapping("/{accountId}")
    public AccountResponse get(@PathVariable String accountId) {
        Account account = getAccount.execute(
                identity.tenantId(), AccountId.of(accountId));
        return AccountResponse.from(account);
    }

    @GetMapping("/{accountId}/balance")
    public BalanceResponse balance(@PathVariable String accountId) {
        return BalanceResponse.from(getAccountBalance.execute(
                identity.tenantId(), AccountId.of(accountId)));
    }

    @GetMapping("/{accountId}/entries")
    public List<JournalEntryResponse> entries(@PathVariable String accountId) {
        return listAccountEntries.execute(
                        identity.tenantId(), AccountId.of(accountId)).stream()
                .map(JournalEntryResponse::from)
                .toList();
    }

    public record OpenAccountRequest(
            @NotBlank @Size(max = 255) String name,
            @NotNull AccountType type,
            @NotBlank @Size(max = 16) String assetCode,
            @NotNull @Min(0) @Max(8) Integer assetScale) {
    }
}
