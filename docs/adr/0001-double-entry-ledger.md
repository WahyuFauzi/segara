# ADR-001 — Double-entry ledger as the source of truth

- **Status:** Accepted
- **Date:** 2026-10-19
- **Deciders:** Wahyu Wardana

## Context

Segara models corporate accounts that hold, move, and reconcile funds. The central requirement is **financial correctness**: every movement must be explainable, auditable, and impossible to lose or duplicate. Users will reconcile the internal ledger against an external bank statement, so the internal record must be trustworthy on its own.

Two broad approaches were considered:

1. **Mutable balances** — store `balance` on the account and update it on each transaction.
2. **Immutable journal + derived balances** — record balanced journal entries, derive balances by aggregation.

## Decision

The **double-entry journal is the source of truth**.

- Every money movement produces a `JournalEntry` containing two or more `LedgerLine`s.
- Each entry must balance **per asset**: `sum(debits) == sum(credits)`.
- Account balances are **derived** from ledger lines. They are never mutated directly.
- `Money` is represented as `BigDecimal` with the asset's declared decimal scale. Floating-point types are forbidden.
- Journal entries are immutable once posted. Corrections are made by posting a reversing entry.

## Consequences

**Positive**
- Every balance is explainable by replaying the journal.
- Reconciliation has a precise, auditable counterpart.
- Errors are corrected by reversal, which preserves history — exactly what auditors expect.
- Enables derived queries (point-in-time balances, statements) without a separate balance table.

**Negative / trade-offs**
- Balance queries require aggregation; we will add indexed read models or snapshots if needed.
- Slightly more ceremony than mutating a balance column.
- Developers must internalize the invariant; tests enforce it.

## Enforcement

- `JournalEntry` validates balance in its constructor; an unbalanced entry cannot be constructed.
- `Money` rejects scale overflow and asset mismatches.
- Domain tests cover balanced/unbalanced cases.
- Later: a database-level check and a reconciliation invariant test.

## Alternatives rejected

- **Mutable balance column only** — fast but unauditable and prone to drift; no clean reversal story.
- **Event sourcing for the whole domain** — more machinery than needed for the MVP; the journal already provides the audit trail.
