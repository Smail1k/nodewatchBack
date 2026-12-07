package ru.nodewatch.repository;

import java.time.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import ru.nodewatch.service.RetentionService;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@Import(RetentionService.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@EnabledIfEnvironmentVariable(named = "NODEWATCH_TEST_DB_URL", matches = ".+")
@TestPropertySource(properties = {"spring.datasource.url=${NODEWATCH_TEST_DB_URL}",
        "spring.datasource.username=${NODEWATCH_TEST_DB_USER}", "spring.datasource.password=${NODEWATCH_TEST_DB_PASSWORD}"})
class RetentionIntegrationTest {
    @Autowired private RetentionService service;
    @Autowired private JdbcTemplate jdbc;
    @MockitoBean private Clock clock;
    private static final Instant NOW = Instant.parse("2026-12-04T10:00:00Z");
    private static final Instant CUTOFF = NOW.minus(Duration.ofDays(90));

    private UUID alert(String state, Instant raised, Instant recovered) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO alert(id,state,raised_at,recovered_at,rule_id,object_id,kind,payload) VALUES(?,?,?,?,?,'cpu','THRESHOLD','{}'::jsonb)",
                id, state, java.sql.Timestamp.from(raised), recovered == null ? null : java.sql.Timestamp.from(recovered), UUID.randomUUID());
        return id;
    }
    private boolean exists(UUID id) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM alert WHERE id=?)", Boolean.class, id));
    }
    @Test
    void activeRecoveryTimeAndExactCutoffArePreserved() {
        when(clock.instant()).thenReturn(NOW);
        UUID active = alert("ACTIVE", CUTOFF.minusSeconds(100), null);
        UUID fresh = alert("RECOVERED", CUTOFF.minusSeconds(100), NOW);
        UUID edge = alert("RECOVERED", CUTOFF.minusSeconds(100), CUTOFF);
        UUID invalid = alert("RECOVERED", CUTOFF.minusSeconds(100), null);
        UUID expired = alert("RECOVERED", CUTOFF.minusSeconds(100), CUTOFF.minusSeconds(1));
        UUID event = alert("EVENT", CUTOFF.minusSeconds(1), null);
        UUID eventEdge = alert("EVENT", CUTOFF, null);
        var result = service.cleanup();
        assertEquals(2, result.alertsDeleted());
        assertEquals(1, result.invalidRecoveredAlerts());
        for (UUID id : java.util.List.of(active, fresh, edge, invalid, eventEdge)) assertTrue(exists(id));
        assertFalse(exists(expired)); assertFalse(exists(event));
        assertEquals(0, service.cleanup().alertsDeleted());
    }
}
