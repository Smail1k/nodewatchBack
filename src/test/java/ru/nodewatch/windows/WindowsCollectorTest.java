package ru.nodewatch.windows;

import java.time.*;
import java.util.UUID;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import ru.nodewatch.service.WindowsObservationWriter;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class WindowsCollectorTest {
    @Test
    void failedOrCompletelyUnknownSourceDoesNotCreateFreshSample() throws Exception {
        var probe = mock(WindowsProbe.class);
        var normalizer = mock(WindowsMetricNormalizer.class);
        var writer = mock(WindowsObservationWriter.class);
        var mapper = new ObjectMapper();
        var raw = mapper.readTree("{}");
        when(probe.metrics()).thenReturn(raw);
        when(normalizer.normalize(eq(raw), any(), any(UUID.class))).thenReturn(mapper.readTree("""
                {"cpuPercent":null,"ramTotalBytes":null,"disks":null,"networkInterfaces":null}
                """));
        var collector = new WindowsCollector(probe, normalizer, writer, Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
        collector.metrics();
        verifyNoInteractions(writer);
        when(probe.metrics()).thenThrow(new java.io.IOException("test failure"));
        collector.metrics();
        verify(normalizer).reset();
        verifyNoInteractions(writer);
    }
}
