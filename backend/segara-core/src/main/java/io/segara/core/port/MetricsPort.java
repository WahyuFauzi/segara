package io.segara.core.port;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Framework-free metrics port. Use cases record business signals here; the
 * application module adapts it to Micrometer.
 *
 * <p>Names follow the {@code segara.<area>.<signal>} convention and tags are
 * low-cardinality dimensions such as tenant, asset, action or outcome.
 */
public interface MetricsPort {

    /** Increments a counter by one. */
    void counter(String name, Tag... tags);

    /** Records/overwrites the current value of a gauge. */
    void gauge(String name, double value, Tag... tags);

    /** Times {@code action}, propagating its result and any exception. */
    <T> T time(String name, Supplier<T> action, Tag... tags);

    /** A metric dimension. */
    record Tag(String key, String value) {

        public Tag {
            Objects.requireNonNull(key, "tag key");
            Objects.requireNonNull(value, "tag value");
        }

        public static Tag of(String key, String value) {
            return new Tag(key, value);
        }
    }

    /**
     * No-op port for tests and for contexts where metrics are not wired.
     */
    MetricsPort NOOP = new MetricsPort() {
        @Override
        public void counter(String name, Tag... tags) {
            // no-op
        }

        @Override
        public void gauge(String name, double value, Tag... tags) {
            // no-op
        }

        @Override
        public <T> T time(String name, Supplier<T> action, Tag... tags) {
            return action.get();
        }
    };
}
