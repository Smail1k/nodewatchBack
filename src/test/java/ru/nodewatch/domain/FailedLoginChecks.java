package ru.nodewatch.domain;

import java.time.Instant;
import java.util.List;

public final class FailedLoginChecks {
    private FailedLoginChecks() { }
    public static void run() {
        Instant t = Instant.parse("2026-12-05T00:00:00Z");
        var state = new FailedLoginWindow(null, null, List.of());
        for (int i = 0; i < 4; i++) state = state.accept(t.plusSeconds(i), 5, 300);
        require(state.raisedAt() == null, "four attempts");
        state = state.accept(t.plusSeconds(4), 5, 300);
        require(t.plusSeconds(4).equals(state.raisedAt()), "fifth attempt");
        for (int i = 5; i < 304; i++) state = state.accept(t.plusSeconds(i), 5, 300);
        require(t.plusSeconds(4).equals(state.raisedAt()), "cooldown before boundary");
        state = state.accept(t.plusSeconds(304), 5, 300);
        require(t.plusSeconds(304).equals(state.raisedAt()), "cooldown exact boundary");
        require(state == state.accept(t.plusSeconds(303), 5, 300), "late leaves state unchanged");
        require(state.attempts().size() == 5, "bounded by count");
        var edge = new FailedLoginWindow(null, null, List.of());
        for (int i = 0; i < 4; i++) edge = edge.accept(t, 5, 300);
        require(edge.accept(t.plusSeconds(300), 5, 300).raisedAt() == null, "open left boundary");
        require(t.plusSeconds(300).minusNanos(1).equals(
                edge.accept(t.plusSeconds(300).minusNanos(1), 5, 300).raisedAt()), "inside left boundary");
        var sameTime = edge.accept(t, 5, 300);
        require(t.equals(sameTime.raisedAt()), "different IDs can have identical timestamps");
        var reloaded = new FailedLoginWindow(state.processedAt(), state.raisedAt(), state.attempts());
        require(reloaded.accept(t.plusSeconds(305), 5, 300).equals(state.accept(t.plusSeconds(305), 5, 300)), "value reload");
        System.out.println("Failed-login checks passed: 4/5, window, cooldown, equal/late time, bounded state.");
    }
    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
