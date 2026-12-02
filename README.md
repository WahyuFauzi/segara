# Segara

> **A tree of your organization's financial history.**

Segara is an open-source reference implementation of a **corporate treasury / cash-management backend**: a double-entry ledger with idempotent, approval-gated payments, bulk CSV payment files, and reconciliation against imported CSV bank statements — with settlement behind a pluggable rail interface.

It exists to demonstrate production-grade financial engineering with **Java 21 + Spring Boot 3**, a thin **SolidJS** admin UI, and a planned **Google Cloud** deployment (not built yet). It is **not** a bank, and it never handles real money.

> **Name:** *Segara* comes from *sajaratun* — "tree." The ledger is the organization's financial tree: every transaction is a ring in its history, and the structure grows as the company grows.

---

## Status

**Core treasury MVP + reconciliation + auth/RBAC + bulk CSV payments + admin UI.** The pure domain model, double-entry ledger with derived balances, idempotent payments, maker-checker approvals, JWT authentication, role-based authorization, a simulated settlement rail, bulk CSV payment ingestion, CSV bank-statement import, deterministic ledger-vs-statement matching, break reporting, REST API, Postgres/Flyway persistence, and a transactional outbox are implemented. The SolidJS admin UI now covers login, role-aware navigation, accounts and ledger entries, the payment queue, and statement reconciliation. Cloud deploy remains on the roadmap.

Simulated funds only. No real payment networks. No production use.

---

## Why this exists

This is a **portfolio project** built to demonstrate the patterns that financial backend teams actually care about:

- Double-entry accounting with derived balances
- Idempotent money movement
- Maker-checker (four-eyes) approvals
- Transactional outbox over dual writes (Kafka publishing is roadmap)
- Reconciliation of ledger vs. external statement
- Bulk payment file ingestion
- Auditability

Every design decision is recorded in [`docs/adr/`](docs/adr/).

---

## Architecture

```mermaid
flowchart LR
    UI["SolidJS admin<br/>(thin)"] -->|REST| API

    subgraph API["segara-app (Spring Boot)"]
        direction TB
        WEB["web / REST"]
        CORE["segara-core<br/>use cases + ports"]
        DOM["segara-domain<br/>ledger · money · payments"]
        RAIL["simulated settlement rail"]
        OUTBOX["transactional outbox"]
        WEB --> CORE --> DOM
        CORE --> RAIL
        CORE --> OUTBOX
    end

    API --> PG[("PostgreSQL")]
    OUTBOX -.->|roadmap: publish| KAFKA[["Apache Kafka"]]
    API -.->|roadmap| REDIS[("Redis")]
```

**Module boundaries**

| Module | Responsibility | Depends on |
|--------|----------------|------------|
| `segara-domain` | Pure domain: `Money`, `Asset`, ledger, accounts, payments. No framework. | — |
| `segara-core` | Use cases and outbound ports. | `segara-domain` |
| `segara-app` | Spring Boot wiring: REST, persistence, messaging, rail adapter. | `segara-core`, `segara-domain` |

---

## Tech stack

| Layer | Choice |
|-------|--------|
| Language | Java 21 |
| Backend | Spring Boot 3.4, Spring Data JPA, Spring Security (JWT + BCrypt), Flyway |
| Database | PostgreSQL 16 |
| Events | Transactional outbox (written in the same transaction; the publisher currently logs and marks rows). Kafka (KRaft) publishing is roadmap |
| Cache / locks | Redis is roadmap (in `docker-compose.yml`, not used by the code yet) |
| Frontend | SolidJS + Vite + TypeScript |
| Testing | JUnit 5, Testcontainers, JaCoCo |
| Observability | Micrometer, OpenTelemetry |
| Hosting | Planned: Google Cloud (Cloud Run, Cloud SQL, Firebase Hosting). Not deployed yet |
| License | MIT |

---

## Quickstart

**Prerequisites:** Java 21+, Maven 3.9+, Node 20+. Docker is only needed for the Postgres profile.

### Option A — H2 dev profile (no Docker)

The default profile boots against an in-memory H2 database, so the API is runnable immediately:

```bash
# API on http://localhost:8080
make backend

# UI on http://localhost:5173 (separate terminal)
make frontend
```

### Option B — Postgres profile (production target)

Postgres persistence uses JPA + Flyway. Start the local containers, then run the API with the
`postgres` profile:

```bash
make up
make backend-postgres
```

`docker-compose.yml` is unchanged and also starts Kafka and Redis for later roadmap phases.
Flyway applies `V1__schema.sql`, `V2__reconciliation.sql`, `V3__auth.sql` and
`V4__payment_batch.sql` (tenants, users, seed accounts, statement/reconciliation tables and bulk
payment batches).

### Option C — Neon Postgres (managed; the same database as prod)

The repo-root `.env` (git-ignored) holds the Neon JDBC URL, credentials and JWT secret. The same
database backs the production deploy, so anything you create locally also shows up in prod.

```bash
# API on http://localhost:8080, running the `postgres` profile against Neon
make backend-neon

# UI on http://localhost:5173 (separate terminal)
make frontend
```

Flyway applies any pending migration on startup. Use Neon's **direct** endpoint (the host without
`-pooler`) — Flyway takes a session-level advisory lock, which PgBouncer transaction pooling does
not preserve. The VPS stack (`deploy/compose.yaml`) reads the same values from `deploy/.env` and
no longer starts a local Postgres container.

Useful endpoints:

| URL | What |
|-----|------|
| `http://localhost:8080/v1/auth/login` | Exchange username/password for a JWT |
| `http://localhost:8080/v1/health` | API health |
| `http://localhost:8080/v1/statements` | Imported bank statements |
| `http://localhost:8080/v1/reconciliations` | Reconciliation runs and breaks |
| `http://localhost:8080/v1/payment-batches` | Bulk CSV payment batches and per-row results |
| `http://localhost:8080/actuator/health` | Spring health probes |
| `http://localhost:8080/swagger-ui.html` | OpenAPI UI |
| `http://localhost:8080/h2-console` | H2 console (H2 profile only) |

Stop and clean up:

```bash
make down
```

---

## Testing & coverage

Run the whole backend suite from `backend/`:

```bash
mvn verify
```

This runs **206 tests** (domain 82, core 55, app 69) and generates JaCoCo HTML reports at
`backend/<module>/target/site/jacoco/index.html`.

Coverage is enforced on the framework-free modules (`mvn verify` fails below the threshold):

| Module | Line coverage | Minimum |
|--------|---------------|---------|
| `segara-domain` | **84.1%** | 80% |
| `segara-core` | **95.1%** | 80% |

Excluded from the measurement, as documented in `backend/pom.xml`: identifier value objects
(`io/segara/domain/common/**`) and exception types (`io/segara/domain/exceptions/**`), which
carry no behaviour worth asserting. Everything else — aggregates, money semantics, matcher,
use cases, command validation, parsers, JWT handling and the error mapping — is measured.

Alongside the unit tests the suite contains:

- H2 end-to-end integration tests (HTTP treasury flow, payment batches, reconciliation,
  HTTP-level idempotency race, and the composed bulk-import → approve → settle → reconcile
  journey with zero breaks).
- `PostgresIntegrationTest`: a Testcontainers run of the money, reconciliation and batch flows
  against a real `postgres:16-alpine` instance, including the Flyway migrations and Hibernate
  `ddl-auto=validate`. It is gated with `@Testcontainers(disabledWithoutDocker = true)`: it runs
  automatically when a Docker daemon is reachable (CI, OrbStack) and is skipped — not failed —
  on a Docker-less machine, so plain `mvn verify` stays green.

To run only the Postgres integration test:

```bash
cd backend
mvn -pl segara-app -am -Dtest=PostgresIntegrationTest \
    -Dsurefire.failIfNoSpecifiedTests=false test
```

The container needs a Docker engine exposing API 1.40 or newer (Docker Engine 29 / current
OrbStack are fine); JaCoCo instruments every module, so the coverage data covers the integration
tests too.

---

## MVP notes (core treasury)

The backend implements the first two roadmap slices. Notable contracts:

- **Money is never floating point.** `Money` wraps `BigDecimal` at the asset's declared scale;
  scale overflow and asset mismatch are rejected.
- **The journal is the source of truth.** `JournalEntry` validates a per-asset zero sum in its
  constructor; account balances are derived by summing `ledger_lines` (no balance column).
- **Payments are idempotent.** `POST /v1/payments` requires an `Idempotency-Key` header. The same
  key + payload returns the original payment; the same key + a different payload returns `409`.
- **Maker-checker is enforced.** Payments start in `PENDING_APPROVAL`; the initiator cannot approve
  their own payment. Settlement requires `APPROVED` and posts a balanced settlement journal entry.
- **Authentication is required.** `POST /v1/auth/login` verifies a BCrypt password and returns a
  signed JWT. Every other endpoint (except health, OpenAPI and actuator) requires
  `Authorization: Bearer <token>`. The old `X-Tenant-Id` / `X-User-Id` header stub is gone:
  tenant, user and role always come from the validated token principal.
- **Outbox in the same transaction.** Payment, statement-import and reconciliation events are written
  to `outbox` alongside the business change. The publisher skeleton polls unpublished rows and logs
  them; Kafka wiring is deferred.
- **Settlement is simulated.** `SimulatedSettlementRail` immediately returns a `SIM-…` reference and
  moves no real money.
- **Bulk payments reuse the single-payment path.** `POST /v1/payment-batches/import` parses a CSV
  through the `PaymentBatchParser` port and calls `InitiatePayment` once per valid row. Each row
  therefore gets the same validation, idempotency, outbox event and metrics as a manually initiated
  payment. Per-row failures (bad amount, unknown destination, asset mismatch, malformed row) are
  captured with a reason; the batch reports `PROCESSED`, `PARTIAL_FAILURE` or `FAILED`. The batch id
  is derived from tenant + source account + file content, so re-importing the same file returns the
  original batch and never creates duplicate payments.
- **Statements are immutable imports.** `POST /v1/statements/import` parses canonical CSV through the
  `StatementParser` port and persists the statement plus its lines. Closing balance is derived from
  the opening balance and signed lines; bad CSV returns `422` with a row-level message.
- **Reconciliation is deterministic and two-level.** Lines match by exact reference first, then by
  exact amount + date one-to-one. The derived ledger balance (the same aggregation used by
  `/v1/accounts/{id}/balance`) is compared with the statement closing balance. Every run persists
  its matched counts, unmatched lines and `UNMATCHED_STATEMENT` / `UNMATCHED_LEDGER` /
  `BALANCE_MISMATCH` breaks as portable JSON.

Example flow with `curl` (H2 profile):

```bash
# 1. Log in. The demo seed users are created on first boot (see Auth & RBAC below).
ADMIN_TOKEN=$(curl -s -X POST localhost:8080/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"admin123"}' | jq -r .token)
MAKER_TOKEN=$(curl -s -X POST localhost:8080/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"maker","password":"maker123"}' | jq -r .token)
CHECKER_TOKEN=$(curl -s -X POST localhost:8080/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"checker","password":"checker123"}' | jq -r .token)

# 2. ADMIN opens two USD accounts and funds them from equity.
curl -s -X POST localhost:8080/v1/accounts \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"name":"Operating cash","type":"ASSET","assetCode":"USD","assetScale":2}'

# 3. MAKER initiates a payment (fresh Idempotency-Key per logical request).
curl -s -X POST localhost:8080/v1/payments \
  -H "Authorization: Bearer $MAKER_TOKEN" \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: demo-1' \
  -d '{"sourceAccountId":"...","destinationAccountId":"...","amount":100.00,"reference":"Invoice 42"}'

# 4. CHECKER approves, then settles. The maker cannot approve their own payment.
curl -s -X POST localhost:8080/v1/payments/{id}/approve \
  -H "Authorization: Bearer $CHECKER_TOKEN"
curl -s -X POST localhost:8080/v1/payments/{id}/settle \
  -H "Authorization: Bearer $CHECKER_TOKEN"
```

---

## Auth & RBAC

Authentication is stateless JWT (HMAC-SHA, `jjwt`); passwords are stored as BCrypt hashes only.
The authenticated principal carries `tenantId`, `userId` and `role`, and drives both tenant scoping
and method-level authorization.

### Role matrix

| Action | MAKER | CHECKER | ADMIN |
|--------|:-----:|:-------:|:-----:|
| Read accounts / balances / entries / payments / statements / reconciliations / payment batches | yes | yes | yes |
| Open accounts, post journal entries | — | — | yes |
| Initiate payments | yes | — | yes |
| Import payment batches (bulk CSV) | yes | — | yes |
| Approve / reject / settle payments | — | yes | yes |
| Import bank statements | yes | — | yes |
| Run reconciliation | — | yes | yes |
| Create users | — | — | yes |

The domain rule is unchanged: even an ADMIN cannot approve a payment they initiated
(`PaymentOrder.approve()` rejects self-approval). RBAC is an additional layer on top of it.

### Seed credentials (development/demo only)

| Username | Password | Role |
|----------|----------|------|
| `admin` | `admin123` | ADMIN |
| `maker` | `maker123` | MAKER |
| `checker` | `checker123` | CHECKER |

All three belong to the seed tenant `00000000-0000-0000-0000-000000000001`. Flyway
`V3__auth.sql` seeds them for Postgres; the same rows are inserted at startup on H2. Change the
passwords and the JWT secret before any non-local deployment.

### Configuration

| Property | Env var | Default |
|----------|---------|---------|
| `segara.auth.secret` | `SEGARA_AUTH_SECRET` | dev-only 56-byte secret (must be ≥ 32 bytes) |
| `segara.auth.token-ttl-minutes` | — | `60` |
| `segara.auth.seed-enabled` | — | `true` (H2/dev/test); `false` in the `postgres` profile |
| `segara.security.hsts-enabled` | — | `false` (H2); `true` in the `postgres` profile |

### Endpoints

```bash
# Exchange credentials for a token
curl -s -X POST localhost:8080/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"maker","password":"maker123"}'

# Inspect the authenticated principal
curl -s localhost:8080/v1/auth/me -H "Authorization: Bearer $TOKEN"

# ADMIN creates another user in the caller's tenant
curl -s -X POST localhost:8080/v1/users \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"username":"maker2","password":"maker1234","role":"MAKER"}'
```

Error mapping: bad credentials → `401`; missing/invalid/expired token → `401`; authenticated but
insufficient role → `403`.

## Bulk payment CSV

MAKER and ADMIN users can upload a file of outgoing payments. The source (funding) account is a
request parameter shared by every row; the file only names the destination accounts.

```csv
destinationAccountId,amount,description
11111111-1111-1111-1111-111111111111,125.00,Supplier invoice 42
22222222-2222-2222-2222-222222222222,80.50,October hosting
33333333-3333-3333-3333-333333333333,1250.00,"Consulting retainer, October"
```

- `destinationAccountId` must be an account UUID in the caller's tenant.
- `amount` must be positive and is scaled to the source account's asset (for example 2 places for
  USD).
- `description` is optional and may be quoted when it contains a comma.
- File-level problems (missing/incorrect header, empty file) return `422`. Row-level problems are
  reported per row and do not abort the rest of the batch.

A sample file lives at
[`backend/segara-app/src/test/resources/payments/sample-payments.csv`](backend/segara-app/src/test/resources/payments/sample-payments.csv).

```bash
# Import a batch. Returns the batch with one result per row.
curl -s -X POST "localhost:8080/v1/payment-batches/import?sourceAccountId={accountId}" \
  -H "Authorization: Bearer $MAKER_TOKEN" \
  -F "file=@payments.csv;type=text/csv"

# List batches, or inspect one with its per-row results.
curl -s localhost:8080/v1/payment-batches -H "Authorization: Bearer $CHECKER_TOKEN"
curl -s localhost:8080/v1/payment-batches/{batchId} -H "Authorization: Bearer $CHECKER_TOKEN"
```

Each valid row creates a normal `PENDING_APPROVAL` payment with reference `bulk:<batchId>:<row>` and
idempotency key `bulk:<batchId>:row:<rowIndex>`. The resulting payments then follow the existing
maker-checker flow: CHECKER approves/rejects each payment, and settlement posts the usual balanced
journal entry. The batch reports:

| Status | Meaning |
|--------|---------|
| `PROCESSED` | every row created a payment |
| `PARTIAL_FAILURE` | some rows created a payment, some failed |
| `FAILED` | no row created a payment |

The batch id is derived from tenant + source account + file bytes. Re-importing the same file is
therefore idempotent: the endpoint returns the original batch and no duplicate payments are created.
Batches and their per-row results are an audit record; they do not hold or move money themselves.

## Statement CSV & reconciliation

The canonical CSV has a header row and four columns:

```csv
date,reference,amount,description
2026-10-01,OB-1,1000.00,Opening balance
2026-10-02,PAY-1,-150.00,Supplier payment
2026-10-03,IN-1,50.00,Interest received
2026-10-04,BANK-FEE,-25.00,Account maintenance fee
```

- `date` is ISO `yyyy-MM-dd`.
- `amount` is signed: positive = inflow/credit, negative = outflow/debit. It is scaled to the
  account's asset (for example 2 places for USD).
- `reference` is optional but is the strongest matching key.
- `description` may be empty and may be quoted when it contains a comma.
- The statement period defaults to the min/max line dates. The opening balance defaults to `0`.
  Both can be supplied explicitly at import time.

A sample file lives at
[`backend/segara-app/src/test/resources/statements/sample-statement.csv`](backend/segara-app/src/test/resources/statements/sample-statement.csv).

```bash
# Import a statement for an existing account. Opening balance and period are optional.
curl -s -X POST "localhost:8080/v1/statements/import?accountId={accountId}" \
  -H "Authorization: Bearer $MAKER_TOKEN" \
  -F "file=@statement.csv;type=text/csv"

# Inspect it, then reconcile the account's ledger against the statement.
curl -s localhost:8080/v1/statements/{statementId} \
  -H "Authorization: Bearer $CHECKER_TOKEN"
curl -s -X POST localhost:8080/v1/reconciliations \
  -H "Authorization: Bearer $CHECKER_TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"statementId":"{statementId}"}'

# The run payload contains matchedCount, unmatchedStatement, unmatchedLedger,
# ledger/statement closing balances, and breaks.
curl -s localhost:8080/v1/reconciliations/{reconciliationId} \
  -H "Authorization: Bearer $CHECKER_TOKEN"
```

A run can also be addressed by account and exact statement period instead of a statement id:

```json
{"accountId":"{accountId}","periodStart":"2026-10-01","periodEnd":"2026-10-31"}
```

Reconciliation does not change the ledger. It records an audit run: the matching outcome and every
break remain queryable. Matching is a pure domain function (`StatementMatcher`), so the same rules
can be exercised without a database.

---

## Admin UI (SolidJS)

`frontend/` is a thin **SolidJS + Vite + TypeScript** console over the REST API. The server stays
the source of truth; the UI holds only the JWT and screen state.

### Screens

| Route | What it does | Available actions |
|-------|--------------|-------------------|
| `/login` | Username/password → JWT → `/v1/auth/me` | Sign in (demo role chips fill credentials) |
| `/accounts` | Chart of accounts with derived balances | Read for all roles; **open account** for ADMIN |
| `/accounts/:id` | Balance, metadata, and journal entries for one account | Read for all roles |
| `/payments` | Payment queue with status badges | Initiate for MAKER/ADMIN; approve/reject/settle for CHECKER/ADMIN |
| `/reconciliation` | Statement CSV import, statements list, reconciliation results | Import for MAKER/ADMIN; run for CHECKER/ADMIN |

The UI gates navigation and actions by the role returned from `GET /v1/auth/me`:

| Action exposed in the UI | MAKER | CHECKER | ADMIN |
|--------------------------|:-----:|:-------:|:-----:|
| View accounts, ledger entries, payments, statements | yes | yes | yes |
| Open account | — | — | yes |
| Initiate payment | yes | — | yes |
| Approve / reject / settle | — | yes | yes |
| Import statement | yes | — | yes |
| Run reconciliation | — | yes | yes |

Additional UI rules:

- Payments send a fresh `Idempotency-Key` (`crypto.randomUUID()`) for every submission.
- Approve is hidden for a payment the signed-in user initiated (the backend also rejects
  self-approval).
- `401` clears the stored token and returns to `/login`; `403` and other API failures surface as an
  inline error banner instead of risking an unhandled rejection.
- Every screen handles loading, empty, and error states.

### Running the UI

```bash
# Terminal 1 — API on http://localhost:8080 (H2 profile, no Docker)
make backend

# Terminal 2 — UI on http://localhost:5173
make frontend
```

Vite proxies `/v1` and `/actuator` to `http://localhost:8080`, so no CORS configuration is needed.
Sign in with the [seed credentials](#seed-credentials-developmentdemo-only):
`admin` / `admin123`, `maker` / `maker123`, or `checker` / `checker123`.

### Frontend scripts

```bash
cd frontend
npm install
npm run dev        # Vite dev server (proxy → 8080)
npm run typecheck  # tsc --noEmit, strict TypeScript
npm run build      # typecheck + production bundle into frontend/dist
```

## Observability & hardening

### Metrics

Business metrics are recorded through a framework-free `MetricsPort` in `segara-core` and adapted
to Micrometer in `segara-app`. Scrape them from `/actuator/prometheus`.

| Metric | Type | Tags |
|--------|------|------|
| `segara.payments` | counter | `tenant`, `asset`, `action=initiated\|approved\|settled\|rejected` |
| `segara.payments.settled` | counter | `tenant`, `asset` |
| `segara.payments.initiate.duration` | timer | `tenant` |
| `segara.payment_batches` | counter | `tenant`, `outcome=processed\|partial_failure\|failed` |
| `segara.payment_batch_rows` | counter | `tenant`, `outcome=success\|failure` |
| `segara.reconciliations` | counter | `tenant`, `asset` |
| `segara.reconciliations.breaks` | gauge | `tenant`, `asset` |
| `segara.auth.logins` | counter | `outcome=success\|failure` |
| `segara.journal.posts` | counter | `tenant` |
| `segara.journal.post.duration` | timer | `tenant` |

```bash
curl -s localhost:8080/actuator/prometheus | grep segara_
```

### Request correlation

Every response carries `X-Request-Id`. A well-formed incoming value (8–128 characters from
`A-Z a-z 0-9 . _ -`) is echoed back; otherwise a UUID is generated. The ID is placed in the MDC
as both `requestId` and `correlationId`, so every log line (and JSON log object) is correlated.

```bash
curl -si localhost:8080/v1/health -H 'X-Request-Id: demo-request-123' | grep -i x-request-id
```

### Logging

`logback-spring.xml` selects the format by profile:

- `h2` / `dev` / `test`: human-readable console logs with `[requestId]` inline.
- `postgres` / `prod`: one JSON object per line (logstash encoder), including MDC fields and
  `"service":"segara"` — ready for a log shipper.

### Tracing (opt-in)

Micrometer Tracing (OTel bridge) and the OTLP exporter are on the classpath but **disabled by
default**. Enable them per process:

```bash
SEGARA_TRACING_ENABLED=true \
OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:4318/v1/traces \
java -jar backend/segara-app/target/segara-app-0.1.0-SNAPSHOT.jar
```

`MANAGEMENT_TRACING_SAMPLING_PROBABILITY` overrides the default `1.0` sampling probability. With
tracing disabled there is no tracing overhead and no collector connection is attempted.

### Hardening notes

- Security headers on every response: `X-Content-Type-Options: nosniff`,
  `X-Frame-Options: SAMEORIGIN`, `Referrer-Policy: no-referrer`. HSTS is emitted only when
  `segara.security.hsts-enabled=true` (set in the `postgres` profile).
- Auth endpoints return `Cache-Control: no-store` (plus `Pragma: no-cache`), so tokens are never
  cached.
- The demo JWT secret is refused at startup outside `h2`/`dev`/`test`/`local`; set
  `SEGARA_AUTH_SECRET` to at least 32 bytes. Development profiles log a prominent warning.
- `segara.auth.seed-enabled` is `true` for H2 demo/test but **`false` in the `postgres` profile**
  (Flyway `V3__auth.sql` owns the seed rows there).
- The global error handler returns a generic `500` body (`internal server error`) and never
  includes stack traces or internal messages.
- Money writes are validated at the API edge: payment amounts must be positive and within asset
  scale, references are length-limited, and zero ledger lines are rejected. A duplicate
  `Idempotency-Key` with a different payload returns `409`. Concurrent requests with the same key
  race safely: the unique constraint picks one winner and the loser replays the winner's payment.

---

## Project layout

```
segara/
├── backend/
│   ├── segara-domain/     # pure domain model (no Spring)
│   ├── segara-core/       # use cases + ports
│   └── segara-app/        # Spring Boot app, REST, persistence
├── frontend/              # SolidJS admin UI
├── docs/
│   ├── adr/               # architecture decision records
│   └── architecture.md
├── deploy/                # Google Cloud deployment notes (planned; empty)
├── docker-compose.yml     # Postgres + Kafka + Redis
└── Makefile
```

---

## Design decisions

| ADR | Decision |
|-----|----------|
| [0001](docs/adr/0001-double-entry-ledger.md) | Double-entry ledger as the source of truth |
| [0002](docs/adr/0002-idempotent-payments.md) | Idempotency keys for money movement |
| [0003](docs/adr/0003-transactional-outbox.md) | Transactional outbox for domain events |

---

## Roadmap

| Week | Scope |
|------|-------|
| 1 | Auth/RBAC (JWT, tenants, users, MAKER/CHECKER/ADMIN), accounts, double-entry ledger + tests — done |
| 2 | Payments, idempotency, maker-checker approvals, audit, outbox — done; holds (available balance) deferred |
| 3 | Simulated fiat rail, reconciliation job, history/balance APIs — done |
| 4 | Bulk CSV payment files (CSV statement import + reconciliation matching — done; bulk payment batches — done) |
| 5 | SolidJS admin UI (login, accounts, payments, reconciliation — done), observability, hardening — done |
| 6 | Cloud Run + Firebase Hosting deploy, demo video, docs |

**Non-goals:** real funds, real payment networks, blockchains, KYC/AML, mobile app.

---

## Security notes

- **Simulated funds only.** Do not point this at real accounts.
- JWT HMAC secret and seed passwords are development defaults. Set `SEGARA_AUTH_SECRET` and
  replace seeded credentials before any shared deployment. A non-development profile refuses to
  start with the demo secret or with a secret shorter than 32 bytes.
- Passwords are stored as BCrypt hashes only; raw passwords are never persisted or logged.
- Security headers are set by Spring Security; HSTS is enabled only in the `postgres` profile.
- Auth responses are marked non-cacheable, and unexpected errors return a generic body without
  stack traces or internal details.
- Secrets are read from environment variables locally and **Secret Manager** on GCP.
- This is a reference implementation, not a hardened production system.

---

## License

[MIT](LICENSE) © 2026 Wahyu Wardana
