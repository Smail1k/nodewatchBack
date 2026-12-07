package ru.nodewatch.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Окно уникальных уже принятых попыток; дедупликация ID выполняется в транзакции аудита. */
public record FailedLoginWindow(Instant processedAt, Instant raisedAt, List<Instant> attempts) {
    public FailedLoginWindow { attempts = List.copyOf(attempts); }

    public FailedLoginWindow accept(Instant time, int count, int seconds) {
        if (count < 1 || seconds < 1) throw new IllegalArgumentException("Invalid login window");
        if (processedAt != null && time.isBefore(processedAt)) return this;
        Instant cutoff = time.minusSeconds(seconds);
        var recent = new ArrayList<>(attempts.stream().filter(t -> t.isAfter(cutoff)).toList());
        recent.add(time);
        // Для проверки count достаточно последних count попыток; память не зависит от интенсивности.
        if (recent.size() > count) recent = new ArrayList<>(recent.subList(recent.size() - count, recent.size()));
        boolean raise = recent.size() >= count && (raisedAt == null || !time.isBefore(raisedAt.plusSeconds(seconds)));
        return new FailedLoginWindow(time, raise ? time : raisedAt, recent);
    }
}
