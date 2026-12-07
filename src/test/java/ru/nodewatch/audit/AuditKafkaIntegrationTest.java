package ru.nodewatch.audit;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import ru.nodewatch.repository.AuditEventRepository;
import ru.nodewatch.service.AuditEventPublisher;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;

/** Проверка с настоящим embedded-брокером и отдельной PostgreSQL; тест не имитирует Windows. */
@SpringBootTest(properties = {
        "nodewatch.export.directory=${java.io.tmpdir}/nodewatch-test-${random.uuid}",
        "nodewatch.retention.enabled=false",
        "spring.datasource.url=${NODEWATCH_TEST_DB_URL}",
        "spring.datasource.username=${NODEWATCH_TEST_DB_USER}",
        "spring.datasource.password=${NODEWATCH_TEST_DB_PASSWORD}",
        "nodewatch.audit.topic=nodewatch.audit.test.v1",
        "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}"
})
@ActiveProfiles("audit-kafka")
@EnabledIfEnvironmentVariable(named = "NODEWATCH_TEST_DB_URL", matches = ".+")
@EnabledIfEnvironmentVariable(named = "NODEWATCH_TEST_KAFKA", matches = "true")
@EmbeddedKafka(partitions = 1, topics = "nodewatch.audit.test.v1")
@DirtiesContext
class AuditKafkaIntegrationTest {
    @Autowired
    private AuditEventPublisher publisher;
    @Autowired
    private AuditEventRepository repository;

    @Test
    void deliveryAndReplayProduceOnePersistentEvent() throws Exception {
        var event = AuditEventCodecTest.event();
        try {
            publisher.publish(event).get(15, java.util.concurrent.TimeUnit.SECONDS);
            await().atMost(Duration.ofSeconds(20)).until(() -> repository.existsById(event.id()));
            publisher.publish(event).get(15, java.util.concurrent.TimeUnit.SECONDS);
            // Барьер в той же партиции: его сохранение доказывает завершение обработки повтора.
            var barrier = AuditEventCodecTest.event();
            try {
                publisher.publish(barrier).get(15, java.util.concurrent.TimeUnit.SECONDS);
                await().atMost(Duration.ofSeconds(20)).until(() -> repository.existsById(barrier.id()));
                assertEquals(1, repository.findAllById(java.util.List.of(event.id())).size());
                assertNotNull(repository.findById(event.id()).orElseThrow().getPayload());
            } finally {
                repository.deleteById(barrier.id());
            }
        } finally {
            repository.deleteById(event.id());
        }
    }
}
