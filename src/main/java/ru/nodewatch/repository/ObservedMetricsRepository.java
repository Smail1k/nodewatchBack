package ru.nodewatch.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import ru.nodewatch.entity.ObservedMetrics;

public interface ObservedMetricsRepository extends JpaRepository<ObservedMetrics, java.util.UUID>, JpaSpecificationExecutor<ObservedMetrics> {
    java.util.Optional<ObservedMetrics> findFirstByOrderByMeasuredAtDescIdDesc();
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("DELETE FROM ObservedMetrics e WHERE e.measuredAt < :cutoff")
    int deleteExpired(@org.springframework.data.repository.query.Param("cutoff") java.time.Instant cutoff);
}
