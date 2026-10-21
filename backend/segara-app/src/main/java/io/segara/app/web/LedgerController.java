package io.segara.app.web;

import io.segara.app.web.dto.JournalEntryResponse;
import io.segara.core.usecase.ledger.GetJournalEntry;
import io.segara.core.usecase.ledger.PostJournalEntry;
import io.segara.core.usecase.ledger.PostJournalEntryCommand;
import io.segara.core.usecase.ledger.PostingLine;
import io.segara.domain.common.AccountId;
import io.segara.domain.common.JournalEntryId;
import io.segara.domain.common.TenantId;
import io.segara.domain.ledger.JournalEntry;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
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

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v1/ledger/entries")
public class LedgerController {

    private final PostJournalEntry postJournalEntry;
    private final GetJournalEntry getJournalEntry;
    private final RequestIdentityResolver identity;

    public LedgerController(
            PostJournalEntry postJournalEntry,
            GetJournalEntry getJournalEntry,
            RequestIdentityResolver identity) {
        this.postJournalEntry = postJournalEntry;
        this.getJournalEntry = getJournalEntry;
        this.identity = identity;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public JournalEntryResponse post(@Valid @RequestBody PostEntryRequest request) {
        TenantId tenantId = identity.tenantId();
        List<PostingLine> lines = request.lines().stream()
                .map(line -> {
                    if (line.amount().signum() == 0) {
                        throw new IllegalArgumentException("ledger line amount must not be zero");
                    }
                    return new PostingLine(new AccountId(line.accountId()), line.amount());
                })
                .toList();

        JournalEntry entry = postJournalEntry.execute(new PostJournalEntryCommand(
                tenantId,
                request.description(),
                request.reference(),
                lines));
        return JournalEntryResponse.from(entry);
    }

    @GetMapping("/{entryId}")
    public JournalEntryResponse get(@PathVariable String entryId) {
        return JournalEntryResponse.from(getJournalEntry.execute(
                identity.tenantId(), JournalEntryId.of(entryId)));
    }

    public record PostEntryRequest(
            @NotEmpty @Size(max = 255) String description,
            @Size(max = 255) String reference,
            @NotEmpty @Size(min = 2) List<@Valid LineRequest> lines) {
    }

    public record LineRequest(
            @NotNull UUID accountId,
            @NotNull @Digits(integer = 30, fraction = 8) BigDecimal amount) {
    }
}
