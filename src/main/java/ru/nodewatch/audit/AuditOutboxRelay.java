package ru.nodewatch.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ru.nodewatch.service.AuditOutboxDeliveryService;

@Component
@Profile("audit-kafka")
public class AuditOutboxRelay {
    private static final Logger LOG = LoggerFactory.getLogger(AuditOutboxRelay.class);
    private final AuditOutboxDeliveryService delivery;
    public AuditOutboxRelay(AuditOutboxDeliveryService delivery) { this.delivery = delivery; }
    @Scheduled(fixedDelay = 100, scheduler = "auditOutboxScheduler")
    public void send() {
        try {
            delivery.deliverNext();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } catch (Exception exception) {
            // Содержимое события, параметры подключения и исключение драйвера не журналируются.
            LOG.warn("Audit outbox delivery failed; pending entry retained");
        }
    }
}
