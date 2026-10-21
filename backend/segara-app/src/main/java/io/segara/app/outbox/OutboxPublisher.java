package io.segara.app.outbox;

import io.segara.app.persistence.entity.OutboxEntity;
import io.segara.app.persistence.repository.OutboxJpaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Outbox poller skeleton. The MVP has no Kafka broker locally, so publishing
 * logs the event and marks the row published. A production publisher would
 * send to Kafka before marking the row.
 */
@Component
@ConditionalOnProperty(prefix = "segara.outbox", name = "enabled", havingValue = "true")
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    private final OutboxJpaRepository repository;

    public OutboxPublisher(OutboxJpaRepository repository) {
        this.repository = repository;
    }

    @Scheduled(fixedDelayString = "${segara.outbox.poll-interval-ms:2000}")
    @Transactional
    public void publishPending() {
        List<OutboxEntity> pending = repository.lockUnpublished();
        if (pending.isEmpty()) {
            return;
        }

        Instant now = Instant.now();
        for (OutboxEntity event : pending) {
            log.info("Publishing outbox event {} aggregate={}:{}",
                    event.getEventType(), event.getAggregateType(), event.getAggregateId());
            event.markPublished(now);
        }
        log.debug("Marked {} outbox events as published", pending.size());
    }
}
