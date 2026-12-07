package ru.nodewatch.repository;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.TestPropertySource;
import ru.nodewatch.dto.*;
import static org.junit.jupiter.api.Assertions.*;

/** Проверка настоящих PostgreSQL JSONB-фильтров; использовать только выделенную тестовую БД. */
@DataJpaTest(properties = {"spring.jpa.hibernate.ddl-auto=validate", "spring.jpa.show-sql=false"})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@EnabledIfEnvironmentVariable(named = "NODEWATCH_TEST_DB_URL", matches = ".+")
@TestPropertySource(properties = {
        "spring.datasource.url=${NODEWATCH_TEST_DB_URL}",
        "spring.datasource.username=${NODEWATCH_TEST_DB_USER}",
        "spring.datasource.password=${NODEWATCH_TEST_DB_PASSWORD}"
})
class AuditEventQueryIntegrationTest {
    @Autowired private AuditEventRepository repository;
    private static final Instant FROM = Instant.parse("2026-11-29T09:00:00Z");

    private void insert(UUID id, Instant time, String actor) {
        String json = "{\"category\":\"AUTHENTICATION\",\"actor\":" + actor
                + ",\"object\":\"folder%_name\",\"outcome\":\"FAILURE\"}";
        repository.insertIfAbsent(id, time, json);
    }

    @Test
    void literalSubstringNullsAndExclusiveEndAreRespected() {
        UUID matching = UUID.randomUUID();
        insert(matching, FROM, "\"Alice%_\"");
        insert(UUID.randomUUID(), FROM, "\"Alice-other\"");
        insert(UUID.randomUUID(), FROM, "null");
        insert(UUID.randomUUID(), FROM.plusSeconds(60), "\"Alice%_\"");
        var filter = new EventQuery(FROM, FROM.plusSeconds(60), AuditEventMessage.Category.AUTHENTICATION,
                "ALICE%_", "%_", AuditEventMessage.Outcome.FAILURE, 0, 50, "desc");
        var rows = repository.findAll(AuditEventSpecifications.matching(filter), PageRequest.of(0, 50));
        assertEquals(1, rows.getTotalElements());
        assertEquals(matching, rows.getContent().getFirst().getId());
    }

    @Test
    void timeTieIsSortedByIdAcrossPages() {
        UUID first = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID second = UUID.fromString("00000000-0000-0000-0000-000000000002");
        insert(second, FROM, "\"tie-fixture\"");
        insert(first, FROM, "\"tie-fixture\"");
        var filter = new EventQuery(FROM, FROM.plusSeconds(60), null, "tie-fixture", null, null, 0, 1, "asc");
        var spec = AuditEventSpecifications.matching(filter);
        var sort = Sort.by(Sort.Direction.ASC, "occurredAt", "id");
        var page0 = repository.findAll(spec, PageRequest.of(0, 1, sort));
        var page1 = repository.findAll(spec, PageRequest.of(1, 1, sort));
        assertEquals(2, page0.getTotalElements());
        assertEquals(first, page0.getContent().getFirst().getId());
        assertEquals(second, page1.getContent().getFirst().getId());
    }
}
