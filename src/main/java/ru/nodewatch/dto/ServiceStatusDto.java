package ru.nodewatch.dto;

import java.time.Instant;

public record ServiceStatusDto(String name, String displayName, Instant measuredAt, String state) { }
