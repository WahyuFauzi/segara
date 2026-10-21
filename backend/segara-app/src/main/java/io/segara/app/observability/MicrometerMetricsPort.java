package io.segara.app.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.Tags;
import io.segara.core.port.MetricsPort;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/**
 * Micrometer adapter for the framework-free {@link MetricsPort}.
 *
 * <p>Counters and timers are registered lazily by the registry. Gauges keep a
 * stable reference per name/tag combination because Micrometer holds gauges
 * weakly and re-evaluates their value on scrape.
 */
@Component
public class MicrometerMetricsPort implements MetricsPort {

    private final MeterRegistry registry;
    private final ConcurrentMap<String, AtomicReference<Double>> gauges =
            new ConcurrentHashMap<>();

    public MicrometerMetricsPort(MeterRegistry registry) {
        this.registry = registry;
    }

    @Override
    public void counter(String name, Tag... tags) {
        Counter.builder(name)
                .tags(toMicrometerTags(tags))
                .register(registry)
                .increment();
    }

    @Override
    public void gauge(String name, double value, Tag... tags) {
        String key = gaugeKey(name, tags);
        AtomicReference<Double> holder = gauges.computeIfAbsent(key, ignored -> {
            AtomicReference<Double> reference = new AtomicReference<>(value);
            Gauge.builder(name, reference, state -> state.get().doubleValue())
                    .tags(toMicrometerTags(tags))
                    .register(registry);
            return reference;
        });
        holder.set(value);
    }

    @Override
    public <T> T time(String name, Supplier<T> action, Tag... tags) {
        Timer.Sample sample = Timer.start(registry);
        try {
            return action.get();
        } finally {
            sample.stop(Timer.builder(name)
                    .tags(toMicrometerTags(tags))
                    .register(registry));
        }
    }

    private static Tags toMicrometerTags(Tag... tags) {
        return Tags.of(Arrays.stream(tags)
                .map(tag -> io.micrometer.core.instrument.Tag.of(tag.key(), tag.value()))
                .toList());
    }

    private static String gaugeKey(String name, Tag... tags) {
        StringBuilder key = new StringBuilder(name);
        Arrays.stream(tags)
                .sorted((left, right) -> {
                    int byKey = left.key().compareTo(right.key());
                    return byKey != 0 ? byKey : left.value().compareTo(right.value());
                })
                .forEach(tag -> key.append('|').append(tag.key()).append('=').append(tag.value()));
        return key.toString();
    }
}
