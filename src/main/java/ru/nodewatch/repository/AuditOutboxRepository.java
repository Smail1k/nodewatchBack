package ru.nodewatch.repository;

import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import ru.nodewatch.entity.AuditOutboxEntry;

public interface AuditOutboxRepository extends JpaRepository<AuditOutboxEntry, UUID> {
    @Modifying
    @Query(value = """
            INSERT INTO audit_outbox(id,envelope,created_at) VALUES (:id,:envelope,:created)
            ON CONFLICT(id) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@org.springframework.data.repository.query.Param("id") UUID id,
            @org.springframework.data.repository.query.Param("envelope") String envelope,
            @org.springframework.data.repository.query.Param("created") java.time.Instant created);

    @Query("SELECT count(e)>0 FROM AuditOutboxEntry e WHERE e.id=:id AND e.envelope=:envelope")
    boolean matches(@org.springframework.data.repository.query.Param("id") UUID id,
            @org.springframework.data.repository.query.Param("envelope") String envelope);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<AuditOutboxEntry> findFirstByOrderByDeliveryOrderAsc();
}
