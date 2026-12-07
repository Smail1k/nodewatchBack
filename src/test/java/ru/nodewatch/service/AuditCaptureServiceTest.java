package ru.nodewatch.service;

import java.time.Clock;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;
import ru.nodewatch.audit.AuditEventCodec;
import ru.nodewatch.dto.AuditCapturePosition;
import ru.nodewatch.entity.AuditCaptureState;
import ru.nodewatch.repository.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuditCaptureServiceTest {
    @Test
    void staleCheckpointAndCapacityCannotAdvancePosition() {
        var states = mock(AuditCaptureStateRepository.class);
        var outbox = mock(AuditOutboxRepository.class);
        var state = mock(AuditCaptureState.class);
        var mapper = new ObjectMapper();
        UUID epoch = UUID.randomUUID();
        var checkpoints = mapper.createObjectNode();
        checkpoints.putObject("Security").put("epoch", epoch.toString()).put("recordId", 7)
                .put("fingerprint", "a".repeat(64)).put("gaps", 0);
        when(states.lockState()).thenReturn(Optional.of(state));
        when(state.getCheckpoints()).thenReturn(checkpoints);
        when(state.getRevision()).thenReturn(4L);
        var service = new AuditCaptureService(states, outbox, mock(AuditEventCodec.class), mapper, Clock.systemUTC());
        var expected = new AuditCapturePosition("Security", epoch, 7, "a".repeat(64), 4);
        var next = new AuditCapturePosition("Security", epoch, 8, "b".repeat(64), 4);
        var stale = new AuditCapturePosition("Security", epoch, 7, "a".repeat(64), 3);
        assertThrows(OptimisticLockingFailureException.class, () -> service.stage(stale, next, List.of(), null));
        verifyNoInteractions(outbox);
        when(outbox.count()).thenReturn(10001L);
        assertThrows(IllegalStateException.class, () -> service.stage(expected, next, List.of(), null));
        verify(state, never()).replace(any());
        when(outbox.count()).thenReturn(0L);
        service.stage(expected, next, List.of(), null);
        verify(state).replace(argThat(n -> n.path("Security").path("recordId").asLong() == 8));
        var reset = new AuditCapturePosition("Security", UUID.randomUUID(), 0, null, 4);
        assertThrows(IllegalArgumentException.class, () -> service.stage(expected, reset, List.of(), null));
    }
}
