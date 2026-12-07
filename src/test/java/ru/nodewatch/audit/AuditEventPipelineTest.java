package ru.nodewatch.audit;

import java.util.concurrent.CompletableFuture;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import ru.nodewatch.repository.AuditEventRepository;
import ru.nodewatch.service.AuditEventProcessor;
import ru.nodewatch.service.AuditEventPublisher;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuditEventPipelineTest {
    @Test
    void repeatedDeliveryIsAcceptedButChangedPayloadIsRejected() {
        var repository = mock(AuditEventRepository.class);
        var codec = mock(AuditEventCodec.class);
        var event = AuditEventCodecTest.event();
        when(codec.encode(event)).thenReturn("validated-json");
        var rules = mock(ru.nodewatch.service.FailedLoginRuleService.class);
        var eventRules = mock(ru.nodewatch.service.EventRuleService.class);
        var processor = new AuditEventProcessor(repository, codec, rules, eventRules);
        when(repository.insertIfAbsent(event.id(), event.occurredAt(), "validated-json"))
                .thenReturn(1, 0, 0);
        when(repository.matchesPayload(event.id(), "validated-json")).thenReturn(true, false);
        processor.process(event);
        processor.process(event);
        assertThrows(IllegalStateException.class, () -> processor.process(event));
        verify(rules, times(1)).evaluate(event);
        verify(eventRules, times(1)).evaluate(event);
        verify(repository, times(3)).insertIfAbsent(event.id(), event.occurredAt(), "validated-json");
    }

    @Test
    void databaseFailureIsPropagatedToKafkaContainer() {
        var codec = mock(AuditEventCodec.class);
        var processor = mock(AuditEventProcessor.class);
        var event = AuditEventCodecTest.event();
        when(codec.decode("json")).thenReturn(event);
        doThrow(new IllegalStateException("database unavailable")).when(processor).process(event);
        var consumer = new AuditEventConsumer(codec, processor);
        assertThrows(IllegalStateException.class, () -> consumer.consume(
                new ConsumerRecord<>("test", 0, 0, event.id().toString(), "json")));
    }

    @Test
    void mismatchedKeyIsRejectedBeforePersistence() {
        var codec = mock(AuditEventCodec.class);
        var processor = mock(AuditEventProcessor.class);
        when(codec.decode("json")).thenReturn(AuditEventCodecTest.event());
        var consumer = new AuditEventConsumer(codec, processor);
        assertThrows(IllegalArgumentException.class, () -> consumer.consume(
                new ConsumerRecord<>("test", 0, 0, "wrong-key", "json")));
        verifyNoInteractions(processor);
    }

    @Test
    @SuppressWarnings("unchecked")
    void publisherReturnsBrokerCompletionWithoutPretendingSuccess() {
        KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
        var codec = mock(AuditEventCodec.class);
        var event = AuditEventCodecTest.event();
        when(codec.encode(event)).thenReturn("json");
        var confirmation = new CompletableFuture<SendResult<String, String>>();
        when(kafka.send("test", event.id().toString(), "json")).thenReturn(confirmation);
        var publisher = new AuditEventPublisher(kafka, codec, "test");
        assertSame(confirmation, publisher.publish(event));
        assertFalse(confirmation.isDone());
        confirmation.completeExceptionally(new IllegalStateException("broker unavailable"));
        assertTrue(confirmation.isCompletedExceptionally());
    }
}
