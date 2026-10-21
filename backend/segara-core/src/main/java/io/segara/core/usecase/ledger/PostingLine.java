package io.segara.core.usecase.ledger;

import io.segara.domain.common.AccountId;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * A caller-supplied posting. Positive is a debit, negative is a credit.
 * The asset is inferred from the referenced account.
 */
public record PostingLine(AccountId accountId, BigDecimal amount) {

    public PostingLine {
        Objects.requireNonNull(accountId, "account id");
        Objects.requireNonNull(amount, "amount");
    }
}
