package ru.nodewatch.service;

import java.util.concurrent.CompletableFuture;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;
import ru.nodewatch.audit.AuditEventCodec;
import ru.nodewatch.dto.AuditEventMessage;

@Service
@Profile("audit-kafka")
public class AuditEventPublisher {
    private final KafkaTemplate<String, String> kafka;
    private final AuditEventCodec codec;
    private final String topic;

    public AuditEventPublisher(KafkaTemplate<String, String> kafka, AuditEventCodec codec,
            @Value("${nodewatch.audit.topic:nodewatch.audit.v1}") String topic) {
        this.kafka = kafka;
        this.codec = codec;
        this.topic = topic;
    }

    /** Низкоуровневая публикация; checkpoint сборщика фиксируется отдельно с durable outbox. */
    public CompletableFuture<SendResult<String, String>> publish(AuditEventMessage event) {
        String json = codec.encode(event);
        return kafka.send(topic, event.id().toString(), json);
    }
}
