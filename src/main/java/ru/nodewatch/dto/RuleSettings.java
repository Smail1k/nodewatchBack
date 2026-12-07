package ru.nodewatch.dto;

import java.util.List;
import java.util.UUID;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.*;

public record RuleSettings(
        @JsonProperty(required = true) @NotNull UUID id,
        @JsonProperty(required = true) @NotNull Kind kind,
        @JsonProperty(required = true) @NotNull Boolean enabled,
        @JsonProperty(required = true) @NotNull Severity severity,
        @JsonProperty(required = true) @NotNull List<@NotBlank String> objectIds,
        @JsonProperty(required = true) @DecimalMin("0") @DecimalMax("100") Double threshold,
        @JsonProperty(required = true) @Min(1) Integer durationSeconds,
        @JsonProperty(required = true) @Min(1) Integer windowSeconds,
        @JsonProperty(required = true) @Min(1) Integer count) {
    public enum Kind { CPU_HIGH, RAM_HIGH, DISK_LOW, SERVICE_STOPPED, FAILED_LOGINS,
        ADMIN_RIGHTS_GRANTED, FILE_CHANGED, REGISTRY_CHANGED, AUDIT_TAMPERED, DEVICE_CONNECTED }
    public enum Severity { INFO, WARNING, CRITICAL }

    @com.fasterxml.jackson.annotation.JsonIgnore
    @AssertTrue
    public boolean isConsistent() {
        if (kind == null || objectIds == null) return true;
        if (objectIds.stream().distinct().count() != objectIds.size()) return false;
        return switch (kind) {
            case CPU_HIGH, RAM_HIGH -> objectIds.isEmpty() && threshold != null
                    && Double.isFinite(threshold) && durationSeconds != null && windowSeconds == null && count == null;
            case DISK_LOW -> (!objectIds.isEmpty() || Boolean.FALSE.equals(enabled)) && threshold != null && Double.isFinite(threshold)
                    && durationSeconds == null && windowSeconds == null && count == null;
            case FAILED_LOGINS -> objectIds.isEmpty() && threshold == null && durationSeconds == null
                    && windowSeconds != null && count != null;
            case SERVICE_STOPPED, FILE_CHANGED, REGISTRY_CHANGED -> (!objectIds.isEmpty() || Boolean.FALSE.equals(enabled))
                    && threshold == null && durationSeconds == null && windowSeconds == null && count == null;
            default -> objectIds.isEmpty() && threshold == null && durationSeconds == null
                    && windowSeconds == null && count == null;
        };
    }
}
