package ru.nodewatch.repository;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.nodewatch.entity.StoredAuditEvent;

public interface AuditEventRepository extends JpaRepository<StoredAuditEvent, UUID>, JpaSpecificationExecutor<StoredAuditEvent> {
    /** Повторная доставка не создаёт вторую запись и не перезаписывает первую. */
    @Modifying
    @Query(value = """
            INSERT INTO audit_event (id, occurred_at, payload)
            VALUES (:id, :occurredAt, CAST(:payload AS jsonb))
            ON CONFLICT (id) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("id") UUID id, @Param("occurredAt") Instant occurredAt,
                       @Param("payload") String payload);

    /** Один ID с другим содержимым — конфликт источника, а не корректный повтор. */
    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM audit_event
            WHERE id = :id AND payload = CAST(:payload AS jsonb))
            """, nativeQuery = true)
    boolean matchesPayload(@Param("id") UUID id, @Param("payload") String payload);
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("DELETE FROM StoredAuditEvent e WHERE e.occurredAt < :cutoff")
    int deleteExpired(@org.springframework.data.repository.query.Param("cutoff") java.time.Instant cutoff);
}
