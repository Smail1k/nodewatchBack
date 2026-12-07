package ru.nodewatch.service;

import java.time.Clock;
import java.time.Instant;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.nodewatch.domain.Freshness;
import ru.nodewatch.dto.*;
import ru.nodewatch.entity.*;
import ru.nodewatch.repository.*;

@Service
@Transactional(readOnly = true)
public class OverviewReader {
    private final ObservedMetricsRepository metrics;
    private final MonitoringSettingsRepository settings;
    private final ServiceObservationRepository services;
    private final StoredAlertRepository alerts;
    private final Clock clock;
    private final MonitoredHostRepository host;

    public OverviewReader(ObservedMetricsRepository metrics, MonitoringSettingsRepository settings,
            ServiceObservationRepository services, StoredAlertRepository alerts, Clock clock, MonitoredHostRepository host) {
        this.metrics = metrics;
        this.settings = settings;
        this.services = services;
        this.alerts = alerts;
        this.clock = clock;
        this.host = host;
    }

    public LatestMetricsResponse latest() { return latest(clock.instant()); }

    private LatestMetricsResponse latest(Instant now) {
        var sample = metrics.findFirstByOrderByMeasuredAtDescIdDesc();
        Instant measuredAt = sample.map(ObservedMetrics::getMeasuredAt).orElse(null);
        return new LatestMetricsResponse(now, new FreshnessDto(measuredAt,
                Freshness.at(measuredAt, now), 30), sample.map(ObservedMetrics::getPayload).orElse(null));
    }

    public OverviewResponse overview() {
        Instant now = clock.instant();
        var configured = settings.findById((short) 1);
        Set<String> selected = new LinkedHashSet<>();
        configured.ifPresent(s -> s.getConfiguration().path("services")
                .forEach(name -> selected.add(name.asText())));
        Map<String, ServiceObservation> observations = new HashMap<>();
        services.findAllById(selected).forEach(s -> observations.put(s.getName(), s));
        List<ServiceStatusDto> result = selected.stream().map(name -> {
            var observation = observations.get(name);
            return observation == null ? new ServiceStatusDto(name, null, null, "UNKNOWN")
                    : new ServiceStatusDto(name, observation.getDisplayName(),
                            observation.getMeasuredAt(), observation.getState());
        }).toList();
        String hostname = host.findById((short) 1).map(MonitoredHost::getHostname).orElse(null);
        return new OverviewResponse(now, hostname, latest(now), result, alerts.countByState("ACTIVE"));
    }
}
