package ru.nodewatch.windows;

import java.time.Clock;
import java.util.*;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;
import ru.nodewatch.dto.*;
import ru.nodewatch.service.AuditCaptureService;
import ru.nodewatch.service.SettingsService;

/** Оценка snapshot и передача batch в атомарный сервис; без запуска PowerShell в тестах. */
@Component
public class WindowsAuditBatchProcessor {
    private final AuditCaptureService capture;
    private final WindowsAuditNormalizer normalizer;
    private final SettingsService settings;
    private final Clock clock;
    public WindowsAuditBatchProcessor(AuditCaptureService capture, WindowsAuditNormalizer normalizer,
            SettingsService settings, Clock clock) {
        this.capture = capture; this.normalizer = normalizer; this.settings = settings; this.clock = clock;
    }
    public void process(AuditCapturePosition position, JsonNode raw) {
        if (raw == null || !raw.path("oldest").canConvertToLong() || !raw.path("newest").canConvertToLong()
                || !raw.path("events").isArray() || raw.path("events").size() > 32) throw new IllegalArgumentException("Invalid audit snapshot");
        long oldest = raw.path("oldest").longValue(), newest = raw.path("newest").longValue();
        if (oldest < 0 || newest < oldest || ((oldest == 0) != (newest == 0))) throw new IllegalArgumentException("Invalid audit bounds");
        String gap = null;
        if (position.recordId() > 0) {
            if (newest < position.recordId()) gap = "LOG_CLEARED";
            else if (oldest > position.recordId()) gap = "RECORDS_OVERWRITTEN";
            else if (!position.fingerprint().equals(raw.path("anchorHash").asText(null))) gap = "ANCHOR_CHANGED";
        }
        if (gap != null) {
            capture.stage(position, new AuditCapturePosition(position.channel(), UUID.randomUUID(), 0, null,
                    position.revision()), List.of(), gap);
            return;
        }
        if (raw.path("events").isEmpty()) return;
        var files = settings.get().files();
        var messages = new ArrayList<AuditEventMessage>();
        WindowsAuditRecord last = null;
        long previous = position.recordId();
        for (var item : raw.path("events")) {
            if (!item.path("recordId").canConvertToLong() || !item.path("xml").isTextual()) throw new IllegalArgumentException("Invalid audit item");
            var record = normalizer.normalize(item.path("xml").asText(), position.channel(), position.epoch(), clock.instant(), files);
            if (record.recordId() != item.path("recordId").longValue() || record.recordId() <= previous
                    || record.recordId() < oldest || record.recordId() > newest) throw new IllegalArgumentException("Invalid audit order");
            if (record.event() != null) messages.add(record.event());
            previous = record.recordId(); last = record;
        }
        capture.stage(position, new AuditCapturePosition(position.channel(), position.epoch(),
                last.recordId(), last.fingerprint(), position.revision()), messages, null);
    }
}
