package ru.nodewatch.service;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import ru.nodewatch.entity.AuditOutboxEntry;
import ru.nodewatch.repository.AuditOutboxRepository;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuditOutboxDeliveryServiceTest {
    @Test
    @SuppressWarnings("unchecked")
    void unchangedEnvelopeDeletedOnlyAfterBrokerAck() throws Exception {
        var repository = mock(AuditOutboxRepository.class);
        KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
        var entry = new AuditOutboxEntry(UUID.randomUUID(), "immutable-envelope", Instant.EPOCH);
        when(repository.findFirstByOrderByDeliveryOrderAsc()).thenReturn(Optional.of(entry));
        var delivery = new AuditOutboxDeliveryService(repository, kafka, "test-topic");
        when(kafka.send("test-topic", entry.getId().toString(), entry.getEnvelope()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("unavailable")));
        assertThrows(java.util.concurrent.ExecutionException.class, delivery::deliverNext);
        verify(repository, never()).delete(entry);
        var ack = new SendResult<String, String>(null, null);
        when(kafka.send("test-topic", entry.getId().toString(), entry.getEnvelope()))
                .thenReturn(CompletableFuture.completedFuture(ack));
        delivery.deliverNext();
        verify(repository).delete(entry);
        verify(kafka, times(2)).send("test-topic", entry.getId().toString(), "immutable-envelope");
    }
}
