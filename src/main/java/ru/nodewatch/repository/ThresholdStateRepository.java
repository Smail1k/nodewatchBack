package ru.nodewatch.repository;

import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import ru.nodewatch.entity.*;

public interface ThresholdStateRepository extends JpaRepository<StoredThresholdState, ThresholdStateId> {
    @Modifying
    @Query(value = """
            INSERT INTO threshold_state(rule_id, object_id, active) VALUES (:rule, :object, false)
            ON CONFLICT(rule_id, object_id) DO NOTHING
            """, nativeQuery = true)
    void ensure(@Param("rule") UUID rule, @Param("object") String object);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM StoredThresholdState s WHERE s.id = :id")
    Optional<StoredThresholdState> lockState(@Param("id") ThresholdStateId id);
    @Modifying
    @Query("UPDATE StoredThresholdState s SET s.previousValidAt = null, s.aboveSince = null WHERE s.id.ruleId = :rule")
    void resetPending(@Param("rule") UUID rule);
}
