package ru.nodewatch.service;

import java.time.Instant;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import ru.nodewatch.dto.*;
import ru.nodewatch.entity.*;
import ru.nodewatch.repository.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class FailedLoginRuleServiceTest {
    private final SettingsService settings = mock(SettingsService.class);
    private final FailedLoginStateRepository states = mock(FailedLoginStateRepository.class);
    private final StoredAlertRepository alerts = mock(StoredAlertRepository.class);
    private final ObjectMapper mapper = new ObjectMapper();
    private final FailedLoginRuleService service = new FailedLoginRuleService(settings, states, alerts, mapper);
    private final Instant base = Instant.parse("2026-12-05T00:00:00Z");

    private AuditEventMessage event(int seconds, String target) {
        var details = new HashMap<String, String>();
        details.put("targetAccount", target);
        return new AuditEventMessage(UUID.randomUUID(), base.plusSeconds(seconds), base.plusSeconds(seconds),
                AuditEventMessage.Category.AUTHENTICATION, "different-actor", "LOGON_FAILED", null,
                AuditEventMessage.Outcome.FAILURE, new AuditEventSource("Microsoft-Windows-Security-Auditing",
                "Security", 4625, "1"), details, "test-fixture");
    }
    @Test
    void targetAccountsSeparateAndReplayLateAndUnknownCannotRaise() {
        UUID ruleId = UUID.randomUUID();
        var rule = new RuleSettings(ruleId, RuleSettings.Kind.FAILED_LOGINS, true,
                RuleSettings.Severity.WARNING, List.of(), null, null, 300, 5);
        when(settings.getForEvaluation()).thenReturn(new SettingsDto(1L, 5, 10, 30, 90, 90,
                List.of(), List.of(), List.of(), List.of(rule)));
        var saved = new HashMap<FailedLoginStateId, StoredFailedLoginState>();
        when(states.lockState(any())).thenAnswer(call -> {
            FailedLoginStateId id = call.getArgument(0);
            return Optional.of(saved.computeIfAbsent(id, StoredFailedLoginState::new));
        });
        for (int i = 0; i < 4; i++) {
            service.evaluate(event(i, "HOST\\Alice"));
            service.evaluate(event(i, "HOST\\Bob"));
        }
        verifyNoInteractions(alerts);
        var threshold = event(4, "host\\ALICE");
        service.evaluate(threshold);
        service.evaluate(event(2, "HOST\\Alice"));
        service.evaluate(event(5, null));
        service.evaluate(event(5, "-"));
        assertEquals(2, saved.size());
        var captor = ArgumentCaptor.forClass(StoredAlert.class);
        verify(alerts).save(captor.capture());
        var payload = captor.getValue().getPayload();
        assertEquals("EVENT", payload.path("state").asText());
        assertEquals("EVENT", payload.path("kind").asText());
        assertTrue(payload.path("recoveredAt").isNull());
        assertEquals(threshold.id().toString(), payload.path("sourceEventId").asText());
        assertEquals("FAILED_LOGINS: host\\alice", payload.path("reason").asText());
        assertTrue(payload.path("objectId").asText().matches("account:[0-9a-f]{64}"));
    }
}
