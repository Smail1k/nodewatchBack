package ru.nodewatch.repository;

import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import ru.nodewatch.entity.AdministratorSession;

/** CRUD реализует Spring Data JPA; отзыв требует одного атомарного условного UPDATE. */
public interface SessionRepository extends JpaRepository<AdministratorSession, String> {
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Transactional
    @Query("""
            UPDATE AdministratorSession SET revokedAt = :now, version = version + 1
            WHERE tokenHash = :hash AND revokedAt IS NULL
              AND issuedAt <= :now AND expiresAt > :now
            """)
    int revoke(@Param("hash") String hash, @Param("now") Instant now);
}
