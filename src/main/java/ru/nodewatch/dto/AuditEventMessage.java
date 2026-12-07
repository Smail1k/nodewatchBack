package ru.nodewatch.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Сообщение аудита соответствует AuditEvent согласованного API; неизвестные поля остаются null. */
public record AuditEventMessage(
        @JsonProperty(required = true) @NotNull UUID id,
        @JsonProperty(required = true) @NotNull Instant occurredAt,
        @JsonProperty(required = true) @NotNull Instant receivedAt,
        @JsonProperty(required = true) @NotNull Category category,
        @JsonProperty(required = true) String actor,
        @JsonProperty(required = true) @NotBlank String action,
        @JsonProperty(required = true) String object,
        @JsonProperty(required = true) @NotNull Outcome outcome,
        @JsonProperty(required = true) @NotNull @Valid AuditEventSource source,
        @JsonProperty(required = true) @NotNull Map<String, String> details,
        @JsonProperty(required = true) String hostname) {
    public AuditEventMessage {
        if (details != null) {
            // В отличие от Map.copyOf, сохраняет допустимые неизвестные значения null.
            details = Collections.unmodifiableMap(new LinkedHashMap<>(details));
        }
    }

    public enum Category {
        AUTHENTICATION, COMMAND, RESOURCE_ACCESS, FILE_REGISTRY_PERMISSIONS,
        ACCOUNT, GROUP_PRIVILEGES, CONFIGURATION_FILE, SERVICE, SCHEDULER_AUTORUN,
        AUDIT, REMOTE_CONNECTION, NETWORK_FIREWALL, SOFTWARE, DEVICE_CONNECTION
    }

    public enum Outcome { SUCCESS, FAILURE, UNKNOWN }

    /** Содержимое события не попадает в обычное журналирование объекта. */
    @Override
    public String toString() {
        return "AuditEventMessage[id=" + id + "]";
    }
}
