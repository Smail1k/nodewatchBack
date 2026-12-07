package ru.nodewatch.service;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import ru.nodewatch.dto.*;
import static org.junit.jupiter.api.Assertions.*;

/** Только отдельная PostgreSQL: проверяет реальные транзакции, но не перезапуск JVM/Windows. */
@SpringBootTest(properties = {
        "nodewatch.export.directory=${java.io.tmpdir}/nodewatch-test-${random.uuid}",
        "nodewatch.retention.enabled=false",
        "spring.datasource.url=${NODEWATCH_TEST_DB_URL}",
        "spring.datasource.username=${NODEWATCH_TEST_DB_USER}",
        "spring.datasource.password=${NODEWATCH_TEST_DB_PASSWORD}"
})
@EnabledIfEnvironmentVariable(named = "NODEWATCH_TEST_DB_URL", matches = ".+")
class FailedLoginPersistenceIntegrationTest {
    @Autowired private AuditEventProcessor processor;
    @Autowired private SettingsService settings;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlatformTransactionManager transactions;
    private final Instant base = Instant.parse("2026-12-05T00:00:00Z");
    private final List<UUID> eventIds = new ArrayList<>();

    private AuditEventMessage event(int seconds, String target) {
        UUID id = UUID.randomUUID(); eventIds.add(id);
        var details = new HashMap<String, String>();
        details.put("targetAccount", target);
        return new AuditEventMessage(id, base.plusSeconds(seconds), base.plusSeconds(seconds),
                AuditEventMessage.Category.AUTHENTICATION, null, "LOGON_FAILED", null,
                AuditEventMessage.Outcome.FAILURE, new AuditEventSource("Microsoft-Windows-Security-Auditing",
                "Security", 4625, id.toString()), details, "test-fixture");
    }
    private long alerts(UUID rule) {
        return jdbc.queryForObject("SELECT count(*) FROM alert WHERE rule_id=?", Long.class, rule);
    }
    @Test
    void atomicReplayConcurrencyLateCooldownAndReload() throws Exception {
        var original = settings.get();
        UUID ruleId = UUID.randomUUID();
        var rule = new RuleSettings(ruleId, RuleSettings.Kind.FAILED_LOGINS, true,
                RuleSettings.Severity.WARNING, List.of(), null, null, 300, 5);
        try {
            settings.replace(new SettingsDto(original.revision(), 5, 10, 30, 90, 90,
                    List.of(), List.of(), List.of(), List.of(rule)));
            for (int i = 0; i < 4; i++) processor.process(event(i, "fixture\\Alice"));
            var fifth = event(4, "fixture\\alice");
            new TransactionTemplate(transactions).executeWithoutResult(status -> {
                processor.process(fifth);
                status.setRollbackOnly();
            });
            assertEquals(0, alerts(ruleId));
            assertEquals(0L, jdbc.queryForObject("SELECT count(*) FROM audit_event WHERE id=?", Long.class, fifth.id()));
            // Один ID доставляется конкурентно; аудит, окно и EVENT должны зафиксироваться ровно один раз.
            try (var pool = Executors.newFixedThreadPool(2)) {
                var start = new CountDownLatch(1);
                Callable<Boolean> deliver = () -> { start.await(); processor.process(fifth); return true; };
                var a = pool.submit(deliver); var b = pool.submit(deliver); start.countDown();
                assertTrue(a.get(15, TimeUnit.SECONDS)); assertTrue(b.get(15, TimeUnit.SECONDS));
            }
            assertEquals(1, alerts(ruleId));
            assertEquals(1L, jdbc.queryForObject("SELECT count(*) FROM alert WHERE rule_id=? AND source_event_id=?",
                    Long.class, ruleId, fifth.id()));
            assertThrows(org.springframework.dao.DataIntegrityViolationException.class, () -> jdbc.update("""
                    INSERT INTO alert(id,state,payload,raised_at,rule_id,object_id,kind,source_event_id)
                    SELECT ?,state,payload,raised_at,rule_id,object_id,kind,source_event_id FROM alert
                    WHERE rule_id=? AND source_event_id=?
                    """, UUID.randomUUID(), ruleId, fifth.id()));
            processor.process(fifth);
            processor.process(event(2, "fixture\\alice"));
            processor.process(event(5, null));
            for (int i = 0; i < 4; i++) processor.process(event(i, "fixture\\bob"));
            assertEquals(1, alerts(ruleId));
            processor.process(event(4, "fixture\\BOB"));
            assertEquals(2, alerts(ruleId));
            // Каждый вызов читает сохранённое состояние новой транзакцией; это reload, не restart JVM.
            for (int i = 300; i <= 303; i++) processor.process(event(i, "fixture\\alice"));
            assertEquals(2, alerts(ruleId));
            processor.process(event(304, "fixture\\alice"));
            assertEquals(3, alerts(ruleId));
            assertEquals(3L, jdbc.queryForObject("SELECT count(*) FROM alert WHERE rule_id=? AND state='EVENT' AND recovered_at IS NULL", Long.class, ruleId));
            assertEquals(2L, jdbc.queryForObject("SELECT count(*) FROM failed_login_state WHERE rule_id=?", Long.class, ruleId));
        } finally {
            jdbc.update("DELETE FROM failed_login_state WHERE rule_id=?", ruleId);
            jdbc.update("DELETE FROM alert WHERE rule_id=?", ruleId);
            eventIds.forEach(id -> jdbc.update("DELETE FROM audit_event WHERE id=?", id));
            var current = settings.get();
            settings.replace(original.withRevision(current.revision()));
        }
    }
}
