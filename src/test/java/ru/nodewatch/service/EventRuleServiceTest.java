package ru.nodewatch.service;

import java.time.Instant;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import ru.nodewatch.dto.*;
import ru.nodewatch.entity.StoredAlert;
import ru.nodewatch.repository.StoredAlertRepository;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EventRuleServiceTest {
    private final SettingsService settings = mock(SettingsService.class);
    private final StoredAlertRepository alerts = mock(StoredAlertRepository.class);
    private final EventRuleService service = new EventRuleService(settings, alerts, new ObjectMapper());
    private RuleSettings rule(RuleSettings.Kind kind, String... objects) {
        return new RuleSettings(UUID.randomUUID(), kind, true, RuleSettings.Severity.WARNING,
                List.of(objects), null, null, null, null);
    }
    private AuditEventMessage event(int id, Map<String, String> details) {
        return new AuditEventMessage(UUID.randomUUID(), Instant.EPOCH, Instant.EPOCH,
                AuditEventMessage.Category.FILE_REGISTRY_PERMISSIONS, null, "TEST_FIXTURE", null,
                AuditEventMessage.Outcome.SUCCESS, new AuditEventSource("Microsoft-Windows-Security-Auditing",
                "Security", id, "1"), details, "test-fixture");
    }
    private void configure(RuleSettings... rules) {
        when(settings.getForEvaluation()).thenReturn(new SettingsDto(1L, 5, 10, 30, 90, 90,
                List.of(), List.of("C:\\Cfg\\config.ini"), List.of("HKLM\\Software\\NodeWatchFixture"), List.of(rules)));
    }
    @Test
    void administrativeGroupUsesSidAndSpecialLogonDoesNotMeanGrant() {
        configure(rule(RuleSettings.Kind.ADMIN_RIGHTS_GRANTED));
        service.evaluate(event(4672, Map.of("TargetSid", "S-1-5-32-544")));
        service.evaluate(event(4732, Map.of("TargetSid", "S-1-5-32-545")));
        verifyNoInteractions(alerts);
        var source = event(4732, Map.of("TargetSid", "S-1-5-32-544", "MemberSid", "S-1-5-21-1-2-3-1001"));
        service.evaluate(source);
        var captor = ArgumentCaptor.forClass(StoredAlert.class);
        verify(alerts).save(captor.capture());
        assertEquals("S-1-5-21-1-2-3-1001", captor.getValue().getPayload().path("objectId").asText());
        assertEquals(source.id().toString(), captor.getValue().getPayload().path("sourceEventId").asText());
        assertTrue(captor.getValue().getPayload().path("recoveredAt").isNull());
    }
    @Test
    void selectedFileRequiresObservedWriteAndRegistryRequiresPathBoundary() {
        configure(rule(RuleSettings.Kind.FILE_CHANGED, "C:\\Cfg\\config.ini"),
                rule(RuleSettings.Kind.REGISTRY_CHANGED, "HKLM\\Software\\NodeWatchFixture"));
        service.evaluate(event(4663, Map.of("ObjectName", "C:\\Cfg\\config.ini", "AccessMask", "0x1")));
        service.evaluate(event(4657, Map.of("ObjectName", "\\REGISTRY\\MACHINE\\Software\\NodeWatchFixtureOther")));
        verifyNoInteractions(alerts);
        service.evaluate(event(4663, Map.of("ObjectName", "c:/cfg/config.ini", "AccessMask", "0x2")));
        service.evaluate(event(4657, Map.of("ObjectName", "\\REGISTRY\\MACHINE\\Software\\NodeWatchFixture\\Child")));
        var captor = ArgumentCaptor.forClass(StoredAlert.class);
        verify(alerts, times(2)).save(captor.capture());
        assertTrue(captor.getAllValues().get(0).getPayload().path("reason").asText().contains("не доказано"));
        assertEquals("EVENT", captor.getAllValues().get(1).getPayload().path("state").asText());
    }
    @Test
    void deviceAndAuditAreEventFactsWithoutRecovery() {
        configure(rule(RuleSettings.Kind.DEVICE_CONNECTED), rule(RuleSettings.Kind.AUDIT_TAMPERED));
        service.evaluate(event(6416, Map.of("DeviceId", "test-fixture-device")));
        service.evaluate(event(4719, Map.of()));
        var source = event(1102, Map.of());
        service.evaluate(new AuditEventMessage(source.id(), source.occurredAt(), source.receivedAt(),
                AuditEventMessage.Category.AUDIT, null, source.action(), null, source.outcome(),
                new AuditEventSource("Microsoft-Windows-Eventlog", "Security", 1102, "2"), Map.of(), source.hostname()));
        verify(alerts, times(3)).save(any());
    }
}
