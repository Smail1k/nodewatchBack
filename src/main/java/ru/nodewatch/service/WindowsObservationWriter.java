package ru.nodewatch.service;

import java.time.Instant;
import java.util.*;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.nodewatch.entity.*;
import ru.nodewatch.repository.*;

@Service
public class WindowsObservationWriter {
    private final ObservedMetricsRepository metrics;
    private final MonitoredHostRepository host;
    private final MonitoringSettingsRepository settings;
    private final ServiceObservationRepository services;
    private final ThresholdRuleService rules;
    public WindowsObservationWriter(ObservedMetricsRepository metrics, MonitoredHostRepository host,
            MonitoringSettingsRepository settings, ServiceObservationRepository services, ThresholdRuleService rules) {
        this.metrics = metrics; this.host = host; this.settings = settings; this.services = services; this.rules = rules;
    }
    @Transactional
    public void metrics(JsonNode payload, String hostname) {
        Instant time = Instant.parse(payload.path("measuredAt").asText());
        metrics.save(new ObservedMetrics(UUID.fromString(payload.path("id").asText()), time, payload));
        rules.evaluate(payload);
        if (hostname != null && !hostname.isBlank()) host.save(new MonitoredHost(hostname, time));
    }
    @Transactional
    public void services(JsonNode raw, Instant time) {
        if (!raw.path("services").isArray()) throw new IllegalArgumentException("Invalid service observation");
        var config = settings.findById((short) 1);
        if (config.isEmpty()) return;
        var byName = new HashMap<String, JsonNode>();
        raw.path("services").forEach(s -> byName.put(s.path("name").asText().toLowerCase(Locale.ROOT), s));
        rules.services(raw, time);
        for (var selected : config.get().getConfiguration().path("services")) {
            String name = selected.asText();
            var found = byName.get(name.toLowerCase(Locale.ROOT));
            String state = found == null ? "UNKNOWN" : switch (found.path("state").asText()) {
                case "Running" -> "RUNNING";
                case "Stopped" -> "STOPPED";
                case "Start Pending" -> "START_PENDING";
                case "Stop Pending" -> "STOP_PENDING";
                case "Paused" -> "PAUSED";
                case "Pause Pending" -> "PAUSE_PENDING";
                case "Continue Pending" -> "CONTINUE_PENDING";
                default -> "UNKNOWN";
            };
            services.observe(name, found == null ? null : found.path("displayName").asText(null), time, state);
        }
    }
}
