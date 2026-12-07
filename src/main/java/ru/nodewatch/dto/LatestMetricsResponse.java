package ru.nodewatch.dto;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;

public record LatestMetricsResponse(Instant serverTime, FreshnessDto freshness, JsonNode sample) { }
