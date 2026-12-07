package ru.nodewatch.service;

import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.nodewatch.repository.AuditOutboxRepository;

@Service
@Profile("audit-kafka")
public class AuditOutboxDeliveryService {
    private final AuditOutboxRepository repository;
    private final KafkaTemplate<String, String> kafka;
    private final String topic;
    public AuditOutboxDeliveryService(AuditOutboxRepository repository, KafkaTemplate<String, String> kafka,
            @Value("${nodewatch.audit.topic:nodewatch.audit.v1}") String topic) {
        this.repository = repository; this.kafka = kafka; this.topic = topic;
    }
    @Transactional(rollbackFor = Exception.class)
    public void deliverNext() throws Exception {
        var next = repository.findFirstByOrderByDeliveryOrderAsc();
        if (next.isEmpty()) return;
        var entry = next.get();
        // Передаётся сохранённый JSON без новой нормализации или нового receivedAt.
        kafka.send(topic, entry.getId().toString(), entry.getEnvelope()).get(10, TimeUnit.SECONDS);
        // Сбой commit допускает повтор, который дедуплицируется обработчиком audit_event.
        repository.delete(entry);
    }
}
