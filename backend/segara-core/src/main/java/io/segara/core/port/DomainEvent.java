package io.segara.core.port;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;

/**
 * Event to be appended to the transactional outbox in the same transaction as
 * the business change.
 */
public record DomainEvent(
        String aggregateType,
        String aggregateId,
        String eventType,
        Map<String, Object> payload,
        Instant occurredAt) {

    public DomainEvent {
        Objects.requireNonNull(aggregateType, "aggregate type");
        Objects.requireNonNull(aggregateId, "aggregate id");
        Objects.requireNonNull(eventType, "event type");
        payload = Map.copyOf(Objects.requireNonNull(payload, "payload"));
        Objects.requireNonNull(occurredAt, "occurred at");
    }
}
