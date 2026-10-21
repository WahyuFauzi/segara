package io.segara.app.web.dto;

import io.segara.domain.ledger.LedgerLine;

import java.math.BigDecimal;

public record LedgerLineResponse(
        String accountId,
        BigDecimal amount,
        boolean debit) {

    public static LedgerLineResponse from(LedgerLine line) {
        return new LedgerLineResponse(
                line.accountId().toString(),
                line.amount().amount(),
                line.isDebit());
    }
}
