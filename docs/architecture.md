# Architecture

## Style

**Modular monolith.** One deployable Spring Boot application with enforced module boundaries, rather than microservices. This keeps local development and reasoning simple while preserving clean seams for later extraction.

## Modules

```
segara-domain   pure Java. Money, Asset, Account, JournalEntry, LedgerLine,
                PaymentOrder, PaymentStatus, BankStatement, StatementLine,
                ReconciliationRun, StatementMatcher. No Spring, no I/O.

segara-core     use cases + outbound ports (repositories, SettlementRail,
                StatementParser). Depends only on segara-domain.

segara-app      Spring Boot wiring: REST controllers, JPA adapters, CSV parser,
                Kafka outbox, simulated rail, configuration. Depends on core + domain.
```

Dependency rule: `app → core → domain`. Never the reverse.

## Runtime flow — a payment

```mermaid
sequenceDiagram
    participant C as Client
    participant W as REST (app)
    participant S as PaymentService (core)
    participant D as Domain
    participant DB as PostgreSQL
    participant O as Outbox publisher
    participant K as Kafka

    C->>W: POST /v1/payments (Idempotency-Key)
    W->>S: initiate(command)
    S->>S: check idempotency key
    S->>D: build PaymentOrder (PENDING_APPROVAL)
    S->>DB: save order + outbox row (one tx)
    DB-->>S: committed
    S-->>W: 201 Created
    W-->>C: 201 Created

    O->>DB: poll unpublished outbox
    O->>K: publish payment.initiated
    O->>DB: mark published
```

## Data flow — ledger

1. A command produces a `JournalEntry` with balanced `LedgerLine`s.
2. The entry is persisted in one transaction.
3. Balances are derived by aggregating lines per account and asset.
4. Reconciliation compares derived balances with an imported statement.

## Data flow — reconciliation

1. **Import.** `POST /v1/statements/import` sends CSV bytes through the `StatementParser` port. The
   `CsvStatementParser` adapter validates the header and rows, then `ImportStatement` maps lines onto
   the account's asset and persists a `BankStatement` plus `statement.imported` in one transaction.
2. **Match.** `ReconcileStatement` loads the statement and the account's journal entries for the
   statement period, converts the account's lines to `LedgerPosting`s, and calls the pure
   `StatementMatcher`.
3. **Two-level outcome.** Lines match by exact reference first, then by exact amount + date
   one-to-one. Remaining lines become `UNMATCHED_STATEMENT` / `UNMATCHED_LEDGER` breaks. The derived
   ledger closing balance (`GetAccountBalance`, no stored balance column) is compared with the
   statement closing balance and produces `BALANCE_MISMATCH` when they differ.
4. **Record.** The `ReconciliationRun` stores matched counts, unmatched lines, breaks and both closing
   balances as portable JSON, with `reconciliation.completed` appended to the outbox in the same
   transaction.

## External seams

| Seam | Interface | MVP adapter | Future |
|------|-----------|-------------|--------|
| Settlement | `SettlementRail` | `SimulatedSettlementRail` | SEPA/SWIFT, local MY rails, crypto testnet |
| Events | outbox table | Kafka publisher | CDC / Debezium |
| Statements | statement parser | CSV | MT940 |

## Non-functional posture

- **Correctness over cleverness**: explicit invariants, tests around money paths.
- **Observability**: Micrometer metrics, OpenTelemetry traces.
- **Security**: tenant isolation, RBAC, secrets from the environment / Secret Manager.
- **Deployability**: container image → Cloud Run; managed Postgres → Cloud SQL.
