package io.segara.core.support;

import io.segara.core.port.DomainEvent;
import io.segara.core.port.OutboxPort;

import java.util.ArrayList;
import java.util.List;

public class RecordingOutbox implements OutboxPort {

    private final List<DomainEvent> events = new ArrayList<>();

    @Override
    public void append(DomainEvent event) {
        events.add(event);
    }

    public List<DomainEvent> events() {
        return List.copyOf(events);
    }
}
