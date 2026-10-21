package io.segara.core.support;

import io.segara.core.port.Clock;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

public class FixedClock implements Clock {

    private Instant now;

    public FixedClock(Instant now) {
        this.now = now;
    }

    @Override
    public Instant now() {
        return now;
    }

    public void advanceSeconds(long seconds) {
        now = now.plus(seconds, ChronoUnit.SECONDS);
    }
}
