package ru.nodewatch.service;

import java.time.Instant;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import ru.nodewatch.entity.*;
import ru.nodewatch.repository.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WindowsObservationWriterTest {
    @Test
    void onlySelectedServicesAreSavedAndMissingIsUnknownNotStopped() throws Exception {
        var metrics = mock(ObservedMetricsRepository.class);
        var host = mock(MonitoredHostRepository.class);
        var settings = mock(MonitoringSettingsRepository.class);
        var services = mock(ServiceObservationRepository.class);
        var config = mock(MonitoringSettings.class);
        var mapper = new ObjectMapper();
        when(config.getConfiguration()).thenReturn(mapper.readTree("{\"services\":[\"Spooler\",\"missing\"]}"));
        when(settings.findById((short) 1)).thenReturn(java.util.Optional.of(config));
        var raw = mapper.readTree("""
                {"services":[{"name":"spooler","displayName":"fixture","state":"Stopped"},
                {"name":"unselected","state":"Running"}]}
                """);
        var writer = new WindowsObservationWriter(metrics, host, settings, services, mock(ThresholdRuleService.class));
        writer.services(raw, Instant.EPOCH);
        verify(services).observe("Spooler", "fixture", Instant.EPOCH, "STOPPED");
        verify(services).observe("missing", null, Instant.EPOCH, "UNKNOWN");
        verifyNoInteractions(metrics, host);
    }
}
