package ru.nodewatch.dto;

import java.util.List;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

public record SettingsDto(
        @JsonProperty(required = true) @NotNull @Min(0) @Max(9223372036854775806L) Long revision,
        @JsonProperty(required = true) @NotNull @Min(5) @Max(5) Integer metricIntervalSeconds,
        @JsonProperty(required = true) @NotNull @Min(10) @Max(10) Integer serviceIntervalSeconds,
        @JsonProperty(required = true) @NotNull @Min(30) @Max(30) Integer metricRetentionDays,
        @JsonProperty(required = true) @NotNull @Min(90) @Max(90) Integer eventRetentionDays,
        @JsonProperty(required = true) @NotNull @Min(90) @Max(90) Integer alertRetentionDays,
        @JsonProperty(required = true) @NotNull List<@NotBlank String> services,
        @JsonProperty(required = true) @NotNull List<@NotBlank String> files,
        @JsonProperty(required = true) @NotNull List<@NotBlank String> registryKeys,
        @JsonProperty(required = true) @NotNull List<@NotNull @Valid RuleSettings> rules) {
    public SettingsDto withRevision(long value) {
        return new SettingsDto(value, metricIntervalSeconds, serviceIntervalSeconds, metricRetentionDays,
                eventRetentionDays, alertRetentionDays, services, files, registryKeys, rules);
    }

    @com.fasterxml.jackson.annotation.JsonIgnore
    @AssertTrue
    public boolean isConsistent() {
        if (rules == null || services == null || files == null || registryKeys == null) return true;
        if (services.stream().distinct().count() != services.size()
                || files.stream().distinct().count() != files.size()
                || registryKeys.stream().distinct().count() != registryKeys.size()) return false;
        if (rules.stream().anyMatch(r -> r == null || r.kind() == null || r.objectIds() == null)) return true;
        if (rules.stream().map(RuleSettings::id).distinct().count() != rules.size()) return false;
        return rules.stream().allMatch(rule -> switch (rule.kind()) {
            case SERVICE_STOPPED -> services.containsAll(rule.objectIds());
            case FILE_CHANGED -> files.containsAll(rule.objectIds());
            case REGISTRY_CHANGED -> registryKeys.containsAll(rule.objectIds());
            default -> true;
        });
    }
}
