package io.segara.app.persistence.adapter;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.segara.app.persistence.entity.OutboxEntity;
import io.segara.app.persistence.repository.OutboxJpaRepository;
import io.segara.core.port.DomainEvent;
import io.segara.core.port.OutboxPort;
import org.springframework.stereotype.Component;

@Component
public class OutboxPersistenceAdapter implements OutboxPort {

    private final OutboxJpaRepository repository;
    private final ObjectMapper objectMapper;

    public OutboxPersistenceAdapter(
            OutboxJpaRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Override
    public void append(DomainEvent event) {
        try {
            String payload = objectMapper.writeValueAsString(event.payload());
            repository.save(OutboxEntity.create(
                    event.aggregateType(),
                    event.aggregateId(),
                    event.eventType(),
                    payload,
                    event.occurredAt()));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("failed to serialize outbox event payload", ex);
        }
    }
}
