package ru.nodewatch.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/** Автомат превышения CPU/RAM; запись оповещений выполняет отдельный прикладной слой. */
public final class ThresholdEvaluator {
    private static final Duration MAX_GAP = Duration.ofSeconds(10);
    private ThresholdEvaluator() { }

    public static ThresholdDecision evaluate(ThresholdState old, Instant time, Double percent,
                                              double threshold, Duration required) {
        Objects.requireNonNull(old);
        Objects.requireNonNull(required);
        if (!Double.isFinite(threshold) || threshold < 0 || threshold > 100 || required.isNegative()) {
            throw new IllegalArgumentException("Invalid threshold parameters");
        }
        if (time == null) {
            return new ThresholdDecision(new ThresholdState(old.lastProcessedAt(), null, null, old.active()),
                    ThresholdDecision.Action.NONE);
        }
        if (old.lastProcessedAt() != null && !time.isAfter(old.lastProcessedAt())) {
            return new ThresholdDecision(old, ThresholdDecision.Action.NONE);
        }
        if (percent == null || !Double.isFinite(percent) || percent < 0 || percent > 100) {
            return new ThresholdDecision(new ThresholdState(time, null, null, old.active()), ThresholdDecision.Action.NONE);
        }
        if (percent <= threshold) {
            return new ThresholdDecision(new ThresholdState(time, time, null, false),
                    old.active() ? ThresholdDecision.Action.RECOVER : ThresholdDecision.Action.NONE);
        }
        boolean gap = old.previousValidAt() == null
                || Duration.between(old.previousValidAt(), time).compareTo(MAX_GAP) > 0;
        Instant since = gap || old.aboveSince() == null ? time : old.aboveSince();
        boolean raise = !old.active() && Duration.between(since, time).compareTo(required) >= 0;
        return new ThresholdDecision(new ThresholdState(time, time, since, old.active() || raise),
                raise ? ThresholdDecision.Action.RAISE : ThresholdDecision.Action.NONE);
    }
}
