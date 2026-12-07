package ru.nodewatch.repository;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.test.context.TestPropertySource;
import jakarta.persistence.EntityManager;
import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@EnabledIfEnvironmentVariable(named = "NODEWATCH_TEST_DB_URL", matches = ".+")
@TestPropertySource(properties = {
        "spring.datasource.url=${NODEWATCH_TEST_DB_URL}",
        "spring.datasource.username=${NODEWATCH_TEST_DB_USER}",
        "spring.datasource.password=${NODEWATCH_TEST_DB_PASSWORD}"
})
class SettingsRevisionIntegrationTest {
    @Autowired private MonitoringSettingsRepository repository;
    @Autowired private EntityManager entityManager;

    @Test
    void staleVersionCannotOverwriteNewSettings() {
        var stale = repository.findById((short) 1).orElseThrow();
        long version = stale.getRevision();
        entityManager.detach(stale);
        var current = repository.findById((short) 1).orElseThrow();
        current.replaceConfiguration(current.getConfiguration(), Instant.parse("2026-12-01T10:00:00Z"));
        repository.saveAndFlush(current);
        assertEquals(version + 1, current.getRevision());
        entityManager.clear();
        stale.replaceConfiguration(stale.getConfiguration(), Instant.parse("2026-12-01T11:00:00Z"));
        assertThrows(OptimisticLockingFailureException.class, () -> repository.saveAndFlush(stale));
    }
}
