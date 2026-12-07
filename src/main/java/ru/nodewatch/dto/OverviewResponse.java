package ru.nodewatch.dto;

import java.time.Instant;
import java.util.List;

public record OverviewResponse(Instant serverTime, String hostname, LatestMetricsResponse metrics,
                               List<ServiceStatusDto> services, long activeAlertCount) { }
