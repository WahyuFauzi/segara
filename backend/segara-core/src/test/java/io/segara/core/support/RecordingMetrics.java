package io.segara.core.support;

import io.segara.core.port.MetricsPort;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;

/**
 * Test double that records metric names so core tests can assert that use
 * cases emit the expected business signals.
 */
public final class RecordingMetrics implements MetricsPort {

    public record Recorded(String name, List<Tag> tags) {
    }

    private final List<Recorded> counters = new CopyOnWriteArrayList<>();
    private final List<Recorded> timers = new CopyOnWriteArrayList<>();
    private final Map<String, Double> gauges = new ConcurrentHashMap<>();

    @Override
    public void counter(String name, Tag... tags) {
        counters.add(new Recorded(name, List.of(tags)));
    }

    @Override
    public void gauge(String name, double value, Tag... tags) {
        gauges.put(name, value);
    }

    @Override
    public <T> T time(String name, Supplier<T> action, Tag... tags) {
        timers.add(new Recorded(name, List.of(tags)));
        return action.get();
    }

    public long count(String name) {
        return counters.stream().filter(metric -> metric.name().equals(name)).count();
    }

    public long count(String name, String tagKey, String tagValue) {
        return counters.stream()
                .filter(metric -> metric.name().equals(name))
                .filter(metric -> metric.tags().stream()
                        .anyMatch(tag -> tag.key().equals(tagKey) && tag.value().equals(tagValue)))
                .count();
    }

    public boolean timed(String name) {
        return timers.stream().anyMatch(metric -> metric.name().equals(name));
    }

    public Double gauge(String name) {
        return gauges.get(name);
    }
}
