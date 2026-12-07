package ru.nodewatch.service;

import java.nio.file.Files;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import java.util.stream.Stream;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import ru.nodewatch.dto.PeriodQuery;
import ru.nodewatch.entity.ObservedMetrics;
import ru.nodewatch.repository.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CsvExportServiceTest {
    @Test
    void moreThanOnePageIsFullyWrittenHasCorrectHashAndIsDeleted() throws Exception {
        var metrics = mock(ObservedMetricsRepository.class);
        var mapper = new ObjectMapper();
        var rows = new ArrayList<ObservedMetrics>();
        for (int i = 0; i < 205; i++) {
            var sample = mock(ObservedMetrics.class);
            when(sample.getPayload()).thenReturn(mapper.readTree("""
                    {"id":"fixture","measuredAt":"2026-12-01T09:00:00Z","cpuPercent":12,
                    "ramPercent":null,"ramUsedBytes":null,"ramTotalBytes":null,"disks":null,"networkInterfaces":null}
                    """));
            rows.add(sample);
        }
        doReturn(rows.stream()).when(metrics).findBy(org.mockito.ArgumentMatchers.<org.springframework.data.jpa.domain.Specification<ObservedMetrics>>any(), any());
        var service = new CsvExportService(metrics, mock(AuditEventRepository.class), mock(StoredAlertRepository.class), mapper, mock(jakarta.persistence.EntityManager.class), spool());
        var query = new PeriodQuery(Instant.parse("2026-12-01T00:00:00Z"), Instant.parse("2026-12-02T00:00:00Z"),
                0, 1, "asc");
        var export = service.metrics(query);
        try (export) {
            byte[] data = Files.readAllBytes(export.path());
            assertEquals(data.length, export.size());
            assertArrayEquals(new byte[]{(byte) 0xef, (byte) 0xbb, (byte) 0xbf}, Arrays.copyOf(data, 3));
            assertEquals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data)), export.sha256());
            assertEquals(821, Files.readString(export.path()).lines().count());
        }
        assertFalse(Files.exists(export.path()));
    }

    @Test
    void emptySelectionStillContainsBomAndHeader() throws Exception {
        var metrics = mock(ObservedMetricsRepository.class);
        doReturn(Stream.empty()).when(metrics).findBy(org.mockito.ArgumentMatchers.<org.springframework.data.jpa.domain.Specification<ObservedMetrics>>any(), any());
        var service = new CsvExportService(metrics, mock(AuditEventRepository.class), mock(StoredAlertRepository.class), new ObjectMapper(), mock(jakarta.persistence.EntityManager.class), spool());
        try (var export = service.metrics(new PeriodQuery(Instant.EPOCH, Instant.EPOCH.plusSeconds(1), null, null, null))) {
            assertTrue(Files.readString(export.path()).startsWith("\ufeff\"sampleId\""));
            assertEquals(1, Files.readString(export.path()).lines().count());
        }
    }
    private ExportSpool spool() throws Exception {
        var spool = mock(ExportSpool.class);
        when(spool.create()).thenAnswer(call -> Files.createTempFile("nodewatch-export-test-", ".csv"));
        return spool;
    }
}
