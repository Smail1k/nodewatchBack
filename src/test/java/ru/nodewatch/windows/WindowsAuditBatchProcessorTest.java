package ru.nodewatch.windows;

import java.time.Clock;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import ru.nodewatch.dto.*;
import ru.nodewatch.service.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class WindowsAuditBatchProcessorTest {
    private final AuditCaptureService capture = mock(AuditCaptureService.class);
    private final SettingsService settings = mock(SettingsService.class);
    private final ObjectMapper mapper = new ObjectMapper();
    private final WindowsAuditBatchProcessor processor = new WindowsAuditBatchProcessor(capture,
            new WindowsAuditNormalizer(), settings, Clock.systemUTC());
    private final AuditCapturePosition position = new AuditCapturePosition("Security", UUID.randomUUID(), 7, "a".repeat(64), 1);
    @Test
    void clearWrapAndChangedAnchorCreateGapInsteadOfInventedEvents() {
        for (String reason : List.of("LOG_CLEARED", "RECORDS_OVERWRITTEN", "ANCHOR_CHANGED")) {
            var raw = mapper.createObjectNode().put("oldest", reason.equals("RECORDS_OVERWRITTEN") ? 8 : 1)
                    .put("newest", reason.equals("LOG_CLEARED") ? 2 : 10).put("anchorHash", "b".repeat(64));
            raw.putArray("events");
            processor.process(position, raw);
            verify(capture).stage(eq(position), argThat(next -> next.recordId() == 0
                    && !next.epoch().equals(position.epoch())), eq(List.of()), eq(reason));
        }
        verifyNoInteractions(settings);
    }
    @Test
    void unsupportedRecordStillAdvancesButMalformedBatchNeverStages() {
        when(settings.get()).thenReturn(new SettingsDto(1L, 5, 10, 30, 90, 90,
                List.of(), List.of(), List.of(), List.of()));
        var raw = mapper.createObjectNode().put("oldest", 1).put("newest", 8).put("anchorHash", "a".repeat(64));
        var events = raw.putArray("events");
        events.addObject().put("recordId", 8).put("xml", WindowsAuditNormalizerTest.xml(9999, 8, ""));
        processor.process(position, raw);
        verify(capture).stage(eq(position), argThat(n -> n.recordId() == 8), eq(List.of()), isNull());
        clearInvocations(capture);
        events.addObject().put("recordId", 7).put("xml", WindowsAuditNormalizerTest.xml(4625, 7, ""));
        assertThrows(IllegalArgumentException.class, () -> processor.process(position, raw));
        verifyNoInteractions(capture);
    }
}
