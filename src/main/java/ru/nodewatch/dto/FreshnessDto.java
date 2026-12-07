package ru.nodewatch.dto;

import java.time.Instant;
import ru.nodewatch.domain.Freshness;

public record FreshnessDto(Instant lastMeasuredAt, Freshness.State state, int staleAfterSeconds) { }
