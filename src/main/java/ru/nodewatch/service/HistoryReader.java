package ru.nodewatch.service;

import java.time.Clock;
import java.util.UUID;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.nodewatch.dto.*;
import ru.nodewatch.entity.*;
import ru.nodewatch.repository.*;

@Service
@Transactional(readOnly = true)
public class HistoryReader {
    private final ObservedMetricsRepository metrics;
    private final StoredAlertRepository alerts;
    private final Clock clock;
    public HistoryReader(ObservedMetricsRepository metrics, StoredAlertRepository alerts, Clock clock) {
        this.metrics = metrics;
        this.alerts = alerts;
        this.clock = clock;
    }

    public MetricPage metrics(PeriodQuery filter) {
        var page = metrics.findAll(HistorySpecifications.metrics(filter.from(), filter.to()),
                PageRequest.of(filter.page(), filter.size(), sort(filter.order(), "measuredAt")));
        return new MetricPage(clock.instant(), page.getContent().stream().map(ObservedMetrics::getPayload).toList(),
                filter.page(), filter.size(), page.getTotalElements());
    }

    public AlertPage alerts(AlertQuery filter) {
        var page = alerts.findAll(HistorySpecifications.alerts(filter),
                PageRequest.of(filter.page(), filter.size(), sort(filter.order(), "raisedAt")));
        return new AlertPage(clock.instant(), page.getContent().stream().map(StoredAlert::getPayload).toList(),
                filter.page(), filter.size(), page.getTotalElements());
    }

    public JsonNode alert(UUID id) {
        return alerts.findById(id).map(StoredAlert::getPayload)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private Sort sort(String order, String time) { return Sort.by(Sort.Direction.fromString(order), time, "id"); }
}
