package ru.nodewatch.windows;

import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WindowsAuditNormalizerTest {
    private final WindowsAuditNormalizer normalizer = new WindowsAuditNormalizer();
    private final UUID epoch = UUID.randomUUID();
    private final Instant received = Instant.parse("2026-12-05T00:00:10Z");
    static String xml(int id, long record, String data) {
        return """
                <Event xmlns="http://schemas.microsoft.com/win/2004/08/events/event"><System>
                <Provider Name="Microsoft-Windows-Security-Auditing"/><EventID>%d</EventID>
                <Keywords>0x8010000000000000</Keywords><TimeCreated SystemTime="2026-12-05T00:00:00Z"/>
                <EventRecordID>%d</EventRecordID><Channel>Security</Channel><Computer>FIXTURE-HOST</Computer>
                </System><EventData>%s</EventData></Event>
                """.formatted(id, record, data);
    }
    @Test
    void failedTargetIsSeparateFromSubjectAndEnvelopeIdentityStable() {
        String xml = xml(4625, 1, """
                <Data Name="SubjectUserName">reporter</Data><Data Name="SubjectDomainName">HOST</Data>
                <Data Name="TargetUserName">Alice</Data><Data Name="TargetDomainName">HOST</Data>
                <Data Name="CommandLine">fixture-secret-command</Data>
                <Data Name="NewValue">fixture-secret-value</Data>
                """);
        var first = normalizer.normalize(xml, "Security", epoch, received, List.of()).event();
        var retry = normalizer.normalize(xml, "Security", epoch, received.plusSeconds(5), List.of()).event();
        assertEquals(first.id(), retry.id());
        assertNotEquals(first.id(), normalizer.normalize(xml, "Security", UUID.randomUUID(), received, List.of()).event().id());
        assertNull(first.actor());
        assertEquals("HOST\\Alice", first.details().get("targetAccount"));
        assertEquals("HOST\\reporter", first.details().get("subjectAccount"));
        assertEquals(ru.nodewatch.dto.AuditEventMessage.Outcome.FAILURE, first.outcome());
        assertFalse(first.details().containsKey("CommandLine"));
        assertFalse(first.details().containsKey("NewValue"));
        assertEquals("FIXTURE-HOST", first.hostname());
    }
    @Test
    void unknownDomainNotInventedAndUnsupportedEventRetainsPositionOnly() {
        var unknown = normalizer.normalize(xml(4625, 3, "<Data Name=\"TargetUserName\">Alice</Data>"),
                "Security", epoch, received, List.of());
        assertNull(unknown.event().details().get("targetAccount"));
        var unsupported = normalizer.normalize(xml(9999, 4, ""), "Security", epoch, received, List.of());
        assertEquals(4, unsupported.recordId());
        assertNull(unsupported.event());
    }
    @Test
    void xmlCannotLoadExternalContentOrForgeChannel() {
        String external = "<!DOCTYPE Event [<!ENTITY x SYSTEM 'file:///nonexistent-nodewatch-fixture'>]>" + xml(4625, 1, "&x;");
        assertThrows(IllegalArgumentException.class, () -> normalizer.normalize(external, "Security", epoch, received, List.of()));
        assertThrows(IllegalArgumentException.class, () -> normalizer.normalize(xml(4625, 1, ""), "System", epoch, received, List.of()));
    }
    @Test
    void configuredFileIsClassifiedWithoutClaimingContentDiff() {
        String raw = xml(4663, 5, "<Data Name=\"ObjectName\">C:\\Cfg\\settings.ini</Data>");
        assertEquals(ru.nodewatch.dto.AuditEventMessage.Category.CONFIGURATION_FILE,
                normalizer.normalize(raw, "Security", epoch, received, List.of("c:/cfg/settings.ini")).event().category());
    }
}
