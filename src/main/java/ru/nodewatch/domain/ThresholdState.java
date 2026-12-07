package ru.nodewatch.domain;

import java.time.Instant;

/** Неизменяемое состояние для одного правила и объекта; может сохраняться вызывающим сервисом. */
public record ThresholdState(Instant lastProcessedAt, Instant previousValidAt,
                             Instant aboveSince, boolean active) {
    public static ThresholdState initial() { return new ThresholdState(null, null, null, false); }
}
