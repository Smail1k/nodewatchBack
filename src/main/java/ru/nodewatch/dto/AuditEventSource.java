package ru.nodewatch.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;

public record AuditEventSource(
        @JsonProperty(required = true) @NotBlank String provider,
        @JsonProperty(required = true) String channel,
        @JsonProperty(required = true) Integer eventId,
        @JsonProperty(required = true) String recordId) { }
