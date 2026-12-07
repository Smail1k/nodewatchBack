package ru.nodewatch.dto;

import java.time.Instant;
import java.util.List;
import com.fasterxml.jackson.databind.JsonNode;

public record MetricPage(Instant serverTime, List<JsonNode> items, int page, int size, long totalElements) { }
