package io.segara.core.port;

public interface OutboxPort {

    void append(DomainEvent event);
}
