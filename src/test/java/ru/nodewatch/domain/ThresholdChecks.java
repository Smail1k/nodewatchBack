package ru.nodewatch.domain;

import java.time.Duration;
import java.time.Instant;

public final class ThresholdChecks {
    private ThresholdChecks() { }
    private static ThresholdDecision next(ThresholdState state, Instant time, Double value) {
        return ThresholdEvaluator.evaluate(state, time, value, 90, Duration.ofSeconds(60));
    }
    private static void require(boolean value) { if (!value) throw new AssertionError("Threshold check failed"); }
    public static void run() {
        Instant start = Instant.parse("2026-12-04T10:00:00Z");
        ThresholdState state = ThresholdState.initial();
        for (int seconds = 0; seconds <= 50; seconds += 10) {
            var decision = next(state, start.plusSeconds(seconds), 91.0);
            require(decision.action() == ThresholdDecision.Action.NONE);
            state = decision.state();
        }
        var before = next(state, start.plusSeconds(59), 91.0);
        require(!before.state().active());
        var raised = next(before.state(), start.plusSeconds(60), 91.0);
        require(raised.action() == ThresholdDecision.Action.RAISE && raised.state().active());
        require(next(raised.state(), start.plusSeconds(60), 99.0).state().equals(raised.state()));
        require(next(raised.state(), start.plusSeconds(59), 0.0).state().equals(raised.state()));
        var missing = next(raised.state(), start.plusSeconds(65), null);
        require(missing.state().active() && missing.action() == ThresholdDecision.Action.NONE);
        var recovered = next(missing.state(), start.plusSeconds(70), 90.0);
        require(recovered.action() == ThresholdDecision.Action.RECOVER && !recovered.state().active());
        var first = next(ThresholdState.initial(), start, 91.0);
        require(next(first.state(), start.plusSeconds(10), 91.0).state().aboveSince().equals(start));
        var gap = next(first.state(), start.plusSeconds(10).plusNanos(1), 91.0);
        require(gap.state().aboveSince().equals(start.plusSeconds(10).plusNanos(1)));
        require(next(before.state(), null, 91.0).state().aboveSince() == null);
        require(next(raised.state(), null, null).state().active());
        var invalid = next(before.state(), start.plusSeconds(60), Double.NaN);
        require(invalid.state().aboveSince() == null && !invalid.state().active());
        require(next(invalid.state(), start.plusSeconds(65), 91.0).state().aboveSince().equals(start.plusSeconds(65)));
        require(next(raised.state(), start.plusSeconds(120), 91.0).action() == ThresholdDecision.Action.NONE);
        System.out.println("Threshold checks passed: 10s/gap, 59/60s, null/NaN, duplicates/late, active/recovery.");
    }
}
