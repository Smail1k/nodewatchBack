package ru.nodewatch.dto;

import java.util.Set;
import java.util.UUID;

/** Внутренний checkpoint, не HTTP DTO. Fingerprint относится к исходному XML, а не actor. */
public record AuditCapturePosition(String channel, UUID epoch, long recordId, String fingerprint, long revision) {
    public AuditCapturePosition {
        if (!Set.of("Security", "System", "Application").contains(channel) || epoch == null
                || recordId < 0 || revision < 0 || (recordId > 0 && (fingerprint == null
                || !fingerprint.matches("[0-9a-f]{64}")))) throw new IllegalArgumentException("Invalid audit position");
    }
}
