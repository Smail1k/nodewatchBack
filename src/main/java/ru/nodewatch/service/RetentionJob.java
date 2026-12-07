package ru.nodewatch.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Profile("!provision-admin")
@ConditionalOnProperty(name = "nodewatch.retention.enabled", havingValue = "true", matchIfMissing = true)
public class RetentionJob {
    private final RetentionService retention;
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(RetentionJob.class);
    public RetentionJob(RetentionService retention) { this.retention = retention; }

    @Scheduled(fixedDelayString = "${nodewatch.retention.delay-ms:3600000}",
            initialDelayString = "${nodewatch.retention.initial-delay-ms:60000}", scheduler = "retentionScheduler")
    public void cleanup() {
        try {
            var result = retention.cleanup();
            if (result.invalidRecoveredAlerts() > 0) {
                LOG.warn("Recovered alerts without recovery time retained: {}", result.invalidRecoveredAlerts());
            }
            LOG.info("History cleanup: metrics={}, events={}, alerts={}",
                    result.metricsDeleted(), result.eventsDeleted(), result.alertsDeleted());
        } catch (RuntimeException exception) {
            LOG.error("History cleanup failed; transaction rolled back");
        }
    }
}
