package ru.nodewatch.audit;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import ru.nodewatch.dto.AuditEventMessage;
import ru.nodewatch.service.AuditEventProcessor;

@Component
@Profile("audit-kafka")
public class AuditEventConsumer {
    private final AuditEventCodec codec;
    private final AuditEventProcessor processor;

    public AuditEventConsumer(AuditEventCodec codec, AuditEventProcessor processor) {
        this.codec = codec;
        this.processor = processor;
    }

    @KafkaListener(topics = "${nodewatch.audit.topic:nodewatch.audit.v1}")
    public void consume(ConsumerRecord<String, String> record) {
        AuditEventMessage event = codec.decode(record.value());
        if (!event.id().toString().equals(record.key())) {
            throw new IllegalArgumentException("Audit event key mismatch");
        }
        processor.process(event);
    }
}
