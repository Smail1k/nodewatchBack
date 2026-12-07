package ru.nodewatch.domain;

import java.time.Instant;

/** Проверки без зависимостей; также запускаются задачей Gradle check через coreTest. */
public final class DomainChecks {
    private DomainChecks() { }

    public static void main(String[] args) throws java.io.IOException {
        CsvChecks.run();
        CounterChecks.run();
        ThresholdChecks.run();
        ImmediateRuleChecks.run();
        FailedLoginChecks.run();
        Instant now = Instant.parse("2026-11-18T12:00:00Z");
        expect(Freshness.State.UNKNOWN, Freshness.at(null, now));
        expect(Freshness.State.FRESH, Freshness.at(now, now));
        expect(Freshness.State.FRESH, Freshness.at(now.minusSeconds(30).plusNanos(1), now));
        expect(Freshness.State.STALE, Freshness.at(now.minusSeconds(30), now));
        expect(Freshness.State.STALE, Freshness.at(now.minusSeconds(31), now));
        expect(Freshness.State.UNKNOWN, Freshness.at(now.plusNanos(1), now));
        MetricSample missing = new MetricSample(now, null, null);
        expect(null, missing.cpuPercent());
        expect(null, missing.ramPercent());
        expect(0.0, new MetricSample(now, 0.0, 100.0).cpuPercent());
        for (double invalid : new double[]{-0.01, 100.01, Double.NaN,
                Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            rejects(() -> new MetricSample(now, invalid, null));
            rejects(() -> new MetricSample(now, null, invalid));
        }
        rejectsNull(() -> new MetricSample(null, null, null));
        rejectsNull(() -> Freshness.at(now, null));
        System.out.println("Domain checks passed: freshness boundaries, missing data, invalid metrics.");
    }

    private static void expect(Object expected, Object actual) {
        if (!java.util.Objects.equals(expected, actual)) {
            throw new AssertionError("Expected " + expected + ", received " + actual);
        }
    }

    private static void rejects(Runnable action) {
        try {
            action.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("Expected IllegalArgumentException");
    }

    private static void rejectsNull(Runnable action) {
        try {
            action.run();
        } catch (NullPointerException expected) {
            return;
        }
        throw new AssertionError("Expected NullPointerException");
    }
}
