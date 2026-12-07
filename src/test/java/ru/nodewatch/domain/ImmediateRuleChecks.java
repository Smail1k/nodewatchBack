package ru.nodewatch.domain;

import java.time.Instant;

public final class ImmediateRuleChecks {
    private ImmediateRuleChecks() { }
    private static void require(boolean valid) { if (!valid) throw new AssertionError("Immediate rule check failed"); }
    public static void run() {
        Instant time = Instant.parse("2026-12-05T10:00:00Z");
        var first = ImmediateRuleEvaluator.evaluate(ThresholdState.initial(), time, true);
        require(first.action() == ThresholdDecision.Action.RAISE);
        var unknown = ImmediateRuleEvaluator.evaluate(first.state(), time.plusSeconds(5), null);
        require(unknown.state().active() && unknown.action() == ThresholdDecision.Action.NONE);
        require(ImmediateRuleEvaluator.evaluate(unknown.state(), time, false).state().active());
        require(ImmediateRuleEvaluator.evaluate(first.state(), time, true).action() == ThresholdDecision.Action.NONE);
        var normal = ImmediateRuleEvaluator.evaluate(unknown.state(), time.plusSeconds(10), false);
        require(normal.action() == ThresholdDecision.Action.RECOVER);
        require(!normal.state().active());
        for (double free : new double[]{0, 9.999, 10, 100}) {
            var decision = ImmediateRuleEvaluator.evaluate(ThresholdState.initial(), time, free < 10);
            require((decision.action() == ThresholdDecision.Action.RAISE) == (free < 10));
        }
        System.out.println("Immediate rule checks passed: disk boundary, unknown, duplicate, late, raise/recover.");
    }
}
