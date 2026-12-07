package ru.nodewatch.domain;

import java.time.Instant;
import java.util.Objects;

/** Диск/служба: только достоверная норма восстанавливает ACTIVE; поздние точки игнорируются. */
public final class ImmediateRuleEvaluator {
    private ImmediateRuleEvaluator() { }
    public static ThresholdDecision evaluate(ThresholdState old, Instant time, Boolean abnormal) {
        Objects.requireNonNull(old);
        if (time == null || (old.lastProcessedAt() != null && !time.isAfter(old.lastProcessedAt()))) {
            return new ThresholdDecision(old, ThresholdDecision.Action.NONE);
        }
        if (abnormal == null) {
            return new ThresholdDecision(new ThresholdState(time, null, null, old.active()), ThresholdDecision.Action.NONE);
        }
        var action = abnormal == old.active() ? ThresholdDecision.Action.NONE
                : abnormal ? ThresholdDecision.Action.RAISE : ThresholdDecision.Action.RECOVER;
        return new ThresholdDecision(new ThresholdState(time, time, null, abnormal), action);
    }
}
