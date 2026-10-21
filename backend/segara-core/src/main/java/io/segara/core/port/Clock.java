package io.segara.core.port;

import java.time.Instant;

public interface Clock {

    Instant now();
}
