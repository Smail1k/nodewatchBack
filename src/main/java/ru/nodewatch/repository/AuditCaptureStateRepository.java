package ru.nodewatch.repository;

import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import ru.nodewatch.entity.AuditCaptureState;

public interface AuditCaptureStateRepository extends JpaRepository<AuditCaptureState, Short> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM AuditCaptureState s WHERE s.id=1")
    Optional<AuditCaptureState> lockState();
}
