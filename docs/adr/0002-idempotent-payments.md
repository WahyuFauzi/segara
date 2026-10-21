# ADR-002 — Idempotency keys for money movement

- **Status:** Accepted
- **Date:** 2026-10-19
- **Deciders:** Wahyu Wardana

## Context

Clients retry. Networks fail. A user double-clicks "Pay". A mobile client times out and resends. For a payments API, **a retry must never create a second payment**. This is the classic at-least-once delivery problem: the request may arrive more than once, but the effect must happen at most once.

## Decision

Every mutating money endpoint accepts an **`Idempotency-Key`** header.

- The key is **scoped to the tenant** and stored with the resulting resource.
- A unique constraint on `(tenant_id, idempotency_key)` guarantees at most one resource per key.
- On replay with the **same key and same request**, return the **original response** (same resource id, same status).
- On replay with the **same key but a different request payload**, return `409 Conflict`.
- The key is persisted in the same transaction as the business effect, so a crash cannot leave the effect without its key (or vice versa).

## Consequences

**Positive**
- Safe client retries; no duplicate payments.
- Clear, testable contract for API consumers.
- Works with the double-entry ledger: replay does not post a second journal entry.

**Negative / trade-offs**
- Requires clients to generate and reuse keys.
- Keys need a retention policy (e.g. 24–72 hours) to bound storage.
- Payload fingerprinting is needed to detect key reuse with a different body.

## Implementation notes

- Store `idempotency_key` and a hash of the canonical request on the resource (or in a dedicated `idempotency_keys` table if the resource is not 1:1).
- Prefer an insert-first strategy: attempt the unique insert, then execute. Handle the duplicate-key violation as a replay.
- Tests: same key + same payload → same response; same key + different payload → 409; concurrent requests with the same key → one winner.

## Alternatives rejected

- **Client-generated request id stored separately** — similar, but an explicit idempotency key is the well-understood HTTP contract.
- **Deduplication by amount + destination + time window** — heuristic and unsafe; legitimate identical payments exist.
- **No idempotency, rely on client discipline** — unacceptable for money movement.
