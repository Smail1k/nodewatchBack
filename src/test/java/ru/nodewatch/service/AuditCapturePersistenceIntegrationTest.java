package ru.nodewatch.service;

import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import ru.nodewatch.audit.AuditEventCodec;
import ru.nodewatch.dto.*;
import static org.junit.jupiter.api.Assertions.*;

/** Только отдельная БД без работающих reader/relay; чужие outbox-записи не удаляются. */
@SpringBootTest(properties = {
        "nodewatch.export.directory=${java.io.tmpdir}/nodewatch-test-${random.uuid}",
        "nodewatch.retention.enabled=false",
        "spring.datasource.url=${NODEWATCH_TEST_DB_URL}",
        "spring.datasource.username=${NODEWATCH_TEST_DB_USER}",
        "spring.datasource.password=${NODEWATCH_TEST_DB_PASSWORD}"
})
@EnabledIfEnvironmentVariable(named = "NODEWATCH_TEST_DB_URL", matches = ".+")
class AuditCapturePersistenceIntegrationTest {
    @Autowired private AuditCaptureService capture;
    @Autowired private AuditEventCodec codec;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlatformTransactionManager transactions;

    @Test
    void checkpointAndImmutableEnvelopeCommitOrRollbackTogether() {
        String original = jdbc.queryForObject("SELECT checkpoints::text FROM audit_capture_state WHERE id=1", String.class);
        UUID eventId = UUID.randomUUID();
        Instant time = Instant.parse("2026-12-05T00:00:00Z");
        var event = new AuditEventMessage(eventId, time, time, AuditEventMessage.Category.AUDIT,
                null, "TEST_FIXTURE", null, AuditEventMessage.Outcome.UNKNOWN,
                new AuditEventSource("test-fixture", "Security", 1, "1"), Map.of(), "test-fixture");
        try {
            var before = capture.position("Security");
            var next = new AuditCapturePosition("Security", before.epoch(), before.recordId() + 1,
                    "a".repeat(64), before.revision());
            new TransactionTemplate(transactions).executeWithoutResult(status -> {
                capture.stage(before, next, List.of(event), null);
                status.setRollbackOnly();
            });
            assertEquals(before, capture.position("Security"));
            assertEquals(0L, jdbc.queryForObject("SELECT count(*) FROM audit_outbox WHERE id=?", Long.class, eventId));
            capture.stage(before, next, List.of(event), null);
            var committed = capture.position("Security");
            assertEquals(next.recordId(), committed.recordId());
            assertEquals(codec.encode(event), jdbc.queryForObject("SELECT envelope FROM audit_outbox WHERE id=?", String.class, eventId));
            assertThrows(org.springframework.dao.OptimisticLockingFailureException.class,
                    () -> capture.stage(before, next, List.of(event), null));
            var changed = new AuditEventMessage(eventId, time, time.plusSeconds(1), event.category(),
                    event.actor(), event.action(), event.object(), event.outcome(), event.source(), event.details(), event.hostname());
            var newer = new AuditCapturePosition("Security", committed.epoch(), committed.recordId() + 1,
                    "b".repeat(64), committed.revision());
            assertThrows(IllegalStateException.class, () -> capture.stage(committed, newer, List.of(changed), null));
            assertEquals(committed, capture.position("Security"));
        } finally {
            jdbc.update("DELETE FROM audit_outbox WHERE id=?", eventId);
            jdbc.update("UPDATE audit_capture_state SET checkpoints=cast(? AS jsonb),revision=revision+1 WHERE id=1", original);
        }
    }
}
