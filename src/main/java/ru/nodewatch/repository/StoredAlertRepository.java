package ru.nodewatch.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import ru.nodewatch.entity.StoredAlert;

public interface StoredAlertRepository extends JpaRepository<StoredAlert, java.util.UUID>, JpaSpecificationExecutor<StoredAlert> {
    long countByState(String state);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    java.util.Optional<StoredAlert> findByRuleIdAndObjectIdAndState(java.util.UUID ruleId, String objectId, String state);
    long countByStateAndRecoveredAtIsNull(String state);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("""
            DELETE FROM StoredAlert a WHERE
            (a.state = 'EVENT' AND a.raisedAt < :cutoff)
            OR (a.state = 'RECOVERED' AND a.recoveredAt < :cutoff)
            """)
    int deleteExpired(@org.springframework.data.repository.query.Param("cutoff") java.time.Instant cutoff);
}
