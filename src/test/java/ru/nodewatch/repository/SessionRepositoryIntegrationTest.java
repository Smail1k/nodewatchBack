package ru.nodewatch.repository;

import jakarta.persistence.EntityManager;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import ru.nodewatch.entity.AdministratorSession;
import static org.junit.jupiter.api.Assertions.*;

/** Запускается только с явно указанной отдельной тестовой PostgreSQL; транзакции откатываются. */
@DataJpaTest(properties = {"spring.jpa.hibernate.ddl-auto=validate", "spring.jpa.show-sql=false"})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@EnabledIfEnvironmentVariable(named = "NODEWATCH_TEST_DB_URL", matches = ".+")
@TestPropertySource(properties = {
        "spring.datasource.url=${NODEWATCH_TEST_DB_URL}",
        "spring.datasource.username=${NODEWATCH_TEST_DB_USER}",
        "spring.datasource.password=${NODEWATCH_TEST_DB_PASSWORD}"
})
class SessionRepositoryIntegrationTest {
    private static final Instant NOW = Instant.parse("2026-11-23T09:00:00Z");
    private static final String HASH = "a".repeat(64);

    @Autowired
    private SessionRepository repository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void prepareAdministrator() {
        jdbc.update("""
                INSERT INTO administrator (singleton_id, login, password_hash)
                VALUES (1, 'integration-test', 'not-a-real-password-hash')
                ON CONFLICT (singleton_id) DO NOTHING
                """);
    }

    @Test
    void assignedHashIsInsertedAndReadBackWithVersion() {
        var saved = repository.saveAndFlush(newSession());
        assertNotNull(saved.getVersion());
        entityManager.clear();
        var loaded = repository.findById(HASH).orElseThrow();
        assertEquals(NOW, loaded.getIssuedAt());
        assertEquals(NOW.plusSeconds(28800), loaded.getExpiresAt());
        assertTrue(loaded.activeAt(NOW));
    }

    @Test
    void duplicateHashDoesNotOverwriteExistingSession() {
        repository.saveAndFlush(newSession());
        entityManager.clear();
        assertThrows(DataIntegrityViolationException.class,
                () -> repository.saveAndFlush(newSession()));
    }

    @Test
    void revokeIsConditionalAndUpdatesVersionAndPersistenceContext() {
        var saved = repository.saveAndFlush(newSession());
        long previousVersion = saved.getVersion();
        assertEquals(0, repository.revoke(HASH, NOW.minusSeconds(1)));
        assertEquals(0, repository.revoke(HASH, NOW.plusSeconds(28800)));
        assertEquals(1, repository.revoke(HASH, NOW));
        var revoked = repository.findById(HASH).orElseThrow();
        assertEquals(NOW, revoked.getRevokedAt());
        assertEquals(previousVersion + 1, revoked.getVersion().longValue());
        assertFalse(revoked.activeAt(NOW));
        assertEquals(0, repository.revoke(HASH, NOW.plusSeconds(1)));
    }

    private AdministratorSession newSession() {
        return new AdministratorSession(HASH, NOW, NOW.plusSeconds(28800));
    }
}
