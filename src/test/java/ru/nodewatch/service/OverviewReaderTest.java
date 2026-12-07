package ru.nodewatch.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import ru.nodewatch.domain.Freshness;
import ru.nodewatch.entity.*;
import ru.nodewatch.entity.MonitoringSettings;
import ru.nodewatch.entity.ObservedMetrics;
import ru.nodewatch.repository.*;
import ru.nodewatch.repository.MonitoringSettingsRepository;
import ru.nodewatch.repository.ObservedMetricsRepository;
import ru.nodewatch.repository.ServiceObservationRepository;
import ru.nodewatch.repository.StoredAlertRepository;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class OverviewReaderTest {
    private static final Instant NOW = Instant.parse("2026-11-23T09:00:00Z");
    private final ObservedMetricsRepository metrics = mock(ObservedMetricsRepository.class);
    private final MonitoringSettingsRepository settings = mock(MonitoringSettingsRepository.class);
    private final ServiceObservationRepository services = mock(ServiceObservationRepository.class);
    private final StoredAlertRepository alerts = mock(StoredAlertRepository.class);
    private final MonitoredHostRepository host = mock(MonitoredHostRepository.class);
    private final OverviewReader reader = new OverviewReader(
            metrics, settings, services, alerts, Clock.fixed(NOW, ZoneOffset.UTC), host);

    @Test
    void missingMeasurementIsUnknownAndAlertCountComesFromDatabase() {
        when(metrics.findFirstByOrderByMeasuredAtDescIdDesc()).thenReturn(Optional.empty());
        when(settings.findById((short) 1)).thenReturn(Optional.empty());
        when(services.findAllById(anyIterable())).thenReturn(List.of());
        when(alerts.countByState("ACTIVE")).thenReturn(7L);
        var overview = reader.overview();
        assertNull(overview.hostname());
        assertNull(overview.metrics().sample());
        assertEquals(Freshness.State.UNKNOWN, overview.metrics().freshness().state());
        assertEquals(7, overview.activeAlertCount());
        assertTrue(overview.services().isEmpty());
    }

    @Test
    void configuredServiceWithoutObservationIsUnknown() throws Exception {
        var config = mock(MonitoringSettings.class);
        when(config.getConfiguration()).thenReturn(new ObjectMapper().readTree("{\"services\":[\"Spooler\"]}"));
        when(settings.findById((short) 1)).thenReturn(Optional.of(config));
        when(metrics.findFirstByOrderByMeasuredAtDescIdDesc()).thenReturn(Optional.empty());
        when(services.findAllById(anyIterable())).thenReturn(List.of());
        var service = reader.overview().services().getFirst();
        assertEquals("Spooler", service.name());
        assertEquals("UNKNOWN", service.state());
        assertNull(service.measuredAt());
    }

    @Test
    void successfulReadDoesNotMakeOldMeasurementFresh() {
        var sample = mock(ObservedMetrics.class);
        when(sample.getMeasuredAt()).thenReturn(NOW.minusSeconds(30));
        when(metrics.findFirstByOrderByMeasuredAtDescIdDesc()).thenReturn(Optional.of(sample));
        assertEquals(Freshness.State.STALE, reader.latest().freshness().state());
    }
}
