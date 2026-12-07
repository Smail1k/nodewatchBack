package ru.nodewatch.domain;

import java.time.Instant;
import java.util.Objects;

/** Реальное измерение или явно отсутствующее значение без подстановки нуля. */
public record MetricSample(Instant measuredAt, Double cpuPercent, Double ramPercent) {
    public MetricSample {
        Objects.requireNonNull(measuredAt, "measuredAt");
        validatePercent(cpuPercent, "cpuPercent");
        validatePercent(ramPercent, "ramPercent");
    }

    private static void validatePercent(Double value, String field) {
        if (value != null && (!Double.isFinite(value) || value < 0 || value > 100)) {
            throw new IllegalArgumentException(field + " must be null or between 0 and 100");
        }
    }
}
