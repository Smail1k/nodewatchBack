package ru.nodewatch.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/** Оценивает время измерения независимо от успешности HTTP-ответов. */
public final class Freshness {
    public static final Duration STALE_AFTER = Duration.ofSeconds(30);

    private Freshness() { }

    public enum State { FRESH, STALE, UNKNOWN }

    public static State at(Instant measuredAt, Instant referenceTime) {
        Objects.requireNonNull(referenceTime, "referenceTime");
        if (measuredAt == null || measuredAt.isAfter(referenceTime)) {
            return State.UNKNOWN;
        }
        return Duration.between(measuredAt, referenceTime).compareTo(STALE_AFTER) >= 0
                ? State.STALE : State.FRESH;
    }
}
