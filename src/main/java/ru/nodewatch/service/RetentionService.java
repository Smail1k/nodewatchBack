package ru.nodewatch.service;

import java.time.Clock;
import java.time.Duration;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.nodewatch.dto.RetentionResult;
import ru.nodewatch.repository.*;

@Service
public class RetentionService {
    private final ObservedMetricsRepository metrics;
    private final AuditEventRepository events;
    private final StoredAlertRepository alerts;
    private final Clock clock;
    public RetentionService(ObservedMetricsRepository metrics, AuditEventRepository events,
            StoredAlertRepository alerts, Clock clock) {
        this.metrics = metrics; this.events = events; this.alerts = alerts; this.clock = clock;
    }

    /** Единый cutoff на запуск; ошибка БД откатывает все удаления этой транзакции. */
    @Transactional
    public RetentionResult cleanup() {
        var now = clock.instant();
        var cutoff = now.minus(Duration.ofDays(90));
        long invalid = alerts.countByStateAndRecoveredAtIsNull("RECOVERED");
        return new RetentionResult(metrics.deleteExpired(now.minus(Duration.ofDays(30))),
                events.deleteExpired(cutoff), alerts.deleteExpired(cutoff), invalid);
    }
}
