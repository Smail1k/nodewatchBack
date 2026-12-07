package ru.nodewatch.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.nodewatch.entity.MonitoringSettings;

public interface MonitoringSettingsRepository extends JpaRepository<MonitoringSettings, Short> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_READ)
    @org.springframework.data.jpa.repository.Query("SELECT s FROM MonitoringSettings s WHERE s.id = 1")
    java.util.Optional<MonitoringSettings> lockForEvaluation();
}
