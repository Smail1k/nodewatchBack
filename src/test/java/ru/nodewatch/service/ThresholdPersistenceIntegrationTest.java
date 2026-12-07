package ru.nodewatch.service;

import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import ru.nodewatch.dto.*;
import ru.nodewatch.repository.*;
import static org.junit.jupiter.api.Assertions.*;

/** Изменяет только выделенную тестовую БД. Настройки восстанавливаются, созданные строки удаляются. */
@SpringBootTest(properties = "nodewatch.export.directory=${java.io.tmpdir}/nodewatch-test-${random.uuid}")
@EnabledIfEnvironmentVariable(named = "NODEWATCH_TEST_DB_URL", matches = ".+")
@TestPropertySource(properties = {"nodewatch.retention.enabled=false",
        "spring.datasource.url=${NODEWATCH_TEST_DB_URL}", "spring.datasource.username=${NODEWATCH_TEST_DB_USER}",
        "spring.datasource.password=${NODEWATCH_TEST_DB_PASSWORD}"})
class ThresholdPersistenceIntegrationTest {
    @Autowired private WindowsObservationWriter writer;
    @Autowired private SettingsService settings;
    @Autowired private ObjectMapper mapper;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ThresholdStateRepository states;
    @Autowired private StoredAlertRepository alerts;
    @Autowired private ServiceObservationRepository observations;
    @Autowired private PlatformTransactionManager transactions;

    private ObjectNode sample(UUID id, Instant time, Double cpu) {
        var node = mapper.createObjectNode();
        node.put("id", id.toString()).put("measuredAt", time.toString()).put("cpuPercent", cpu).putNull("ramPercent").putNull("ramUsedBytes")
                .putNull("ramTotalBytes").putNull("disks").putNull("networkInterfaces");
        return node;
    }

    @Test
    void persistenceConcurrencyRollbackAndRestartEquivalentReload() throws Exception {
        SettingsDto original = settings.get();
        UUID ruleId = UUID.randomUUID();
        var rule = new RuleSettings(ruleId, RuleSettings.Kind.CPU_HIGH, true, RuleSettings.Severity.WARNING,
                List.of(), 90.0, 60, null, null);
        var ids = new ArrayList<UUID>();
        Instant base = Instant.parse("2026-12-04T10:00:00Z");
        try {
            settings.replace(new SettingsDto(original.revision(), 5, 10, 30, 90, 90,
                    List.of(), List.of(), List.of(), List.of(rule)));
            for (int seconds = 0; seconds <= 50; seconds += 10) {
                UUID id = UUID.randomUUID(); ids.add(id);
                writer.metrics(sample(id, base.plusSeconds(seconds), 91.0), null);
            }
            // Разные транзакции/контексты читают состояние заново после каждого commit.
            assertTrue(alerts.findAll().stream().noneMatch(a -> a.getPayload().path("ruleId").asText().equals(ruleId.toString())));
            var rollback = new TransactionTemplate(transactions);
            UUID rolledBack = UUID.randomUUID();
            rollback.executeWithoutResult(status -> {
                writer.metrics(sample(rolledBack, base.plusSeconds(60), 91.0), null);
                status.setRollbackOnly();
            });
            assertFalse(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM metric_sample WHERE id=?)", Boolean.class, rolledBack));
            UUID at60 = UUID.randomUUID(); ids.add(at60);
            ObjectNode point = sample(at60, base.plusSeconds(60), 91.0);
            try (var pool = Executors.newFixedThreadPool(2)) {
                var start = new CountDownLatch(1);
                var first = pool.submit(() -> { start.await(); writer.metrics(point, null); return true; });
                // Одинаковое время, разные ID снимков: конкурентные доставки одного отсчёта.
                UUID other = UUID.randomUUID(); ids.add(other);
                var second = pool.submit(() -> { start.await(); writer.metrics(sample(other, base.plusSeconds(60), 91.0), null); return true; });
                start.countDown();
                assertTrue(first.get(15, TimeUnit.SECONDS));
                assertTrue(second.get(15, TimeUnit.SECONDS));
            }
            assertEquals(1L, jdbc.queryForObject("SELECT count(*) FROM alert WHERE rule_id=? AND state='ACTIVE'", Long.class, ruleId));
            UUID late = UUID.randomUUID(); ids.add(late);
            writer.metrics(sample(late, base.plusSeconds(59), 0.0), null);
            UUID missing = UUID.randomUUID(); ids.add(missing);
            writer.metrics(sample(missing, base.plusSeconds(65), null), null);
            assertEquals(1L, jdbc.queryForObject("SELECT count(*) FROM alert WHERE rule_id=? AND state='ACTIVE'", Long.class, ruleId));
            UUID normal = UUID.randomUUID(); ids.add(normal);
            writer.metrics(sample(normal, base.plusSeconds(70), 90.0), null);
            assertEquals(1L, jdbc.queryForObject("SELECT count(*) FROM alert WHERE rule_id=? AND state='RECOVERED' AND recovered_at IS NOT NULL", Long.class, ruleId));
            assertEquals(0L, jdbc.queryForObject("SELECT count(*) FROM alert WHERE rule_id=? AND state='ACTIVE'", Long.class, ruleId));
        } finally {
            jdbc.update("DELETE FROM threshold_state WHERE rule_id=?", ruleId);
            jdbc.update("DELETE FROM alert WHERE rule_id=?", ruleId);
            for (UUID id : ids) jdbc.update("DELETE FROM metric_sample WHERE id=?", id);
            settings.replace(original.withRevision(settings.get().revision()));
        }
    }
    @Test
    void diskAndServiceBoundariesUnknownRollbackAndReenable() throws Exception {
        SettingsDto original = settings.get();
        var previousObservation = observations.findById("Spooler");
        UUID diskId = UUID.randomUUID(), serviceId = UUID.randomUUID();
        var disk = new RuleSettings(diskId, RuleSettings.Kind.DISK_LOW, true, RuleSettings.Severity.WARNING,
                List.of("volume-1", "volume-2"), 10.0, null, null, null);
        var service = new RuleSettings(serviceId, RuleSettings.Kind.SERVICE_STOPPED, true, RuleSettings.Severity.WARNING,
                List.of("Spooler"), null, null, null, null);
        var ids = new ArrayList<UUID>();
        Instant time = Instant.parse("2026-12-05T10:00:00Z");
        try {
            settings.replace(new SettingsDto(original.revision(),5,10,30,90,90,List.of("Spooler"),List.of(),List.of(),List.of(disk,service)));
            var first = sample(UUID.randomUUID(), time, null); ids.add(UUID.fromString(first.path("id").asText()));
            first.set("disks", mapper.readTree("[{\"id\":\"volume-1\",\"freePercent\":9},{\"id\":\"volume-2\",\"freePercent\":9}]"));
            writer.metrics(first, null);
            assertEquals(2L, jdbc.queryForObject("SELECT count(*) FROM alert WHERE rule_id=? AND state='ACTIVE'", Long.class, diskId));
            var transaction = new TransactionTemplate(transactions);
            UUID rolledBack = UUID.randomUUID();
            transaction.executeWithoutResult(status -> {
                var normal = sample(rolledBack, time.plusSeconds(5), null);
                normal.set("disks", first.path("disks").deepCopy());
                ((ObjectNode) normal.path("disks").get(0)).put("freePercent", 100);
                writer.metrics(normal, null); status.setRollbackOnly();
            });
            var edge = sample(UUID.randomUUID(), time.plusSeconds(10), null); ids.add(UUID.fromString(edge.path("id").asText()));
            edge.set("disks", mapper.readTree("[{\"id\":\"volume-1\",\"freePercent\":10}]"));
            writer.metrics(edge, null);
            assertEquals(1L, jdbc.queryForObject("SELECT count(*) FROM alert WHERE rule_id=? AND state='ACTIVE'", Long.class, diskId));
            writer.services(mapper.readTree("{\"services\":[{\"name\":\"SPOOLER\",\"state\":\"Stopped\"}]}"), time);
            writer.services(mapper.readTree("{\"services\":[]}"), time.plusSeconds(5));
            assertEquals(1L, jdbc.queryForObject("SELECT count(*) FROM alert WHERE rule_id=? AND state='ACTIVE'", Long.class, serviceId));
            writer.services(mapper.readTree("{\"services\":[{\"name\":\"spooler\",\"state\":\"Running\"}]}"), time.plusSeconds(10));
            assertEquals(0L, jdbc.queryForObject("SELECT count(*) FROM alert WHERE rule_id=? AND state='ACTIVE'", Long.class, serviceId));
            var disabled = new RuleSettings(diskId,disk.kind(),false,disk.severity(),disk.objectIds(),10.0,null,null,null);
            settings.replace(new SettingsDto(settings.get().revision(),5,10,30,90,90,List.of("Spooler"),List.of(),List.of(),List.of(disabled,service)));
            assertEquals(1L, jdbc.queryForObject("SELECT count(*) FROM alert WHERE rule_id=? AND state='ACTIVE'", Long.class, diskId));
            settings.replace(new SettingsDto(settings.get().revision(),5,10,30,90,90,List.of("Spooler"),List.of(),List.of(),List.of(disk,service)));
            assertEquals(1L, jdbc.queryForObject("SELECT count(*) FROM alert WHERE rule_id=? AND state='ACTIVE'", Long.class, diskId));
        } finally {
            for (UUID id : List.of(diskId, serviceId)) {
                jdbc.update("DELETE FROM threshold_state WHERE rule_id=?", id);
                jdbc.update("DELETE FROM alert WHERE rule_id=?", id);
            }
            for (UUID id : ids) jdbc.update("DELETE FROM metric_sample WHERE id=?", id);
            if (previousObservation.isPresent()) observations.saveAndFlush(previousObservation.get());
            else jdbc.update("DELETE FROM service_observation WHERE name='Spooler'");
            settings.replace(original.withRevision(settings.get().revision()));
        }
    }
}
