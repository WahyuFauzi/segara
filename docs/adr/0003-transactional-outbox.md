# ADR-003 — Transactional outbox for domain events

- **Status:** Accepted
- **Date:** 2026-10-19
- **Deciders:** Wahyu Wardana

## Context

When a payment is created, approved, or settled, other parts of the system need to react: notifications, analytics, reconciliation scheduling, audit projections. The naive approach is to write to the database and publish to Kafka in the same request:

```java
repository.save(payment);      // DB commit
kafkaTemplate.send(event);     // may fail after the DB commit
```

This is the **dual-write problem**. If Kafka is unavailable after the DB commit, the event is lost forever. If Kafka succeeds but the DB rolls back, consumers see an event for a payment that does not exist. Either way, the system drifts.

## Decision

Use the **transactional outbox pattern**.

1. In the same database transaction that changes business state, insert an `outbox` row containing the event (type, aggregate id, JSON payload).
2. A separate **outbox publisher** polls unpublished rows (or uses CDC), publishes them to Kafka, and marks them published.
3. Consumers are **idempotent**, because publishing is at-least-once.

The business transaction and the event record commit or roll back together.

## Consequences

**Positive**
- No lost events: the event is durable if and only if the business change is.
- No phantom events: consumers never see an event for a rolled-back change.
- Retries are safe and observable.
- Simple to reason about and to test.

**Negative / trade-offs**
- Events are published with a small delay (polling interval) unless CDC is used.
- Consumers must tolerate duplicates (idempotent handlers).
- Requires an outbox table, a publisher, and a cleanup/retention job.

## Implementation notes

- `outbox` table: `id`, `aggregate_type`, `aggregate_id`, `event_type`, `payload (jsonb)`, `created_at`, `published_at`.
- Index partial on `published_at IS NULL`.
- Publisher uses `SELECT ... FOR UPDATE SKIP LOCKED` to allow multiple instances safely.
- Mark published in the same transaction as the publish acknowledgement (or use at-least-once with idempotent consumers).
- Tests: crash between commit and publish → event still published after restart; duplicate publish → consumer applies once.

## Alternatives rejected

- **Dual write (DB + Kafka)** — loses or fabricates events; rejected.
- **Kafka transactions across DB and broker** — Kafka transactions do not span an external database.
- **Change Data Capture only (e.g. Debezium)** — valid at scale, but extra infrastructure for the MVP; the outbox table is the seam a CDC connector can later consume.
