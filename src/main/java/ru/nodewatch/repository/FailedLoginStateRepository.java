package ru.nodewatch.repository;

import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import ru.nodewatch.entity.FailedLoginStateId;
import ru.nodewatch.entity.StoredFailedLoginState;

public interface FailedLoginStateRepository extends JpaRepository<StoredFailedLoginState, FailedLoginStateId> {
    @Modifying
    @Query(value = """
            INSERT INTO failed_login_state(rule_id,object_id,attempts) VALUES (:rule,:object,'[]'::jsonb)
            ON CONFLICT(rule_id,object_id) DO NOTHING
            """, nativeQuery = true)
    void ensure(@Param("rule") UUID rule, @Param("object") String object);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM StoredFailedLoginState s WHERE s.id = :id")
    Optional<StoredFailedLoginState> lockState(@Param("id") FailedLoginStateId id);

    @Modifying
    @Query(value = """
            UPDATE failed_login_state SET attempts='[]'::jsonb, attempt_count=NULL, window_seconds=NULL
            WHERE rule_id=:rule
            """, nativeQuery = true)
    void resetWindow(@Param("rule") UUID rule);
}
