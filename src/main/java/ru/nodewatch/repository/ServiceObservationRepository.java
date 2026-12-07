package ru.nodewatch.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.nodewatch.entity.ServiceObservation;

public interface ServiceObservationRepository extends JpaRepository<ServiceObservation, String> {

    @Modifying
    @Query(value = """
            INSERT INTO service_observation AS stored (name, display_name, measured_at, state)
            VALUES (:name, :display, :time, :state)
            ON CONFLICT(name) DO UPDATE SET display_name=EXCLUDED.display_name,
                measured_at=EXCLUDED.measured_at, state=EXCLUDED.state
            WHERE stored.measured_at IS NULL OR stored.measured_at < EXCLUDED.measured_at
            """, nativeQuery = true)
    void observe(@Param("name") String name,
                 @Param("display") String display,
                 @Param("time") java.time.Instant time,
                 @Param("state") String state);
}
