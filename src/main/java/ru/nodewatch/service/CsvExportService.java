package ru.nodewatch.service;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import ru.nodewatch.domain.CsvEncoder;
import ru.nodewatch.dto.*;
import ru.nodewatch.repository.*;

@Service
public class CsvExportService {
    private final ObservedMetricsRepository metrics;
    private final AuditEventRepository events;
    private final StoredAlertRepository alerts;
    private final com.fasterxml.jackson.databind.ObjectMapper mapper;
    private final jakarta.persistence.EntityManager entityManager;
    private final ExportSpool spool;
    public CsvExportService(ObservedMetricsRepository metrics, AuditEventRepository events, StoredAlertRepository alerts, com.fasterxml.jackson.databind.ObjectMapper mapper, jakarta.persistence.EntityManager entityManager, ExportSpool spool) {
        this.metrics = metrics;
        this.events = events;
        this.alerts = alerts;
        this.mapper = mapper;
        this.entityManager = entityManager; this.spool = spool;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PreparedExport metrics(PeriodQuery filter) throws IOException, NoSuchAlgorithmException {
        return prepare(writer -> {
            CsvEncoder.row(writer, List.of("sampleId", "measuredAt", "metric", "objectId", "value", "unit"));
            try (var rows = metrics.findBy(HistorySpecifications.metrics(filter.from(), filter.to()),
                    q -> q.sortBy(sort(filter.order(), "measuredAt")).stream())) {
                var iterator = rows.iterator();
                while (iterator.hasNext()) {
                    var sample = iterator.next();
                    metric(writer, sample.getPayload());
                    entityManager.detach(sample);
                }
            }
        });
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PreparedExport events(EventQuery filter) throws IOException, NoSuchAlgorithmException {
        return prepare(writer -> {
            CsvEncoder.row(writer, List.of("id", "occurredAt", "receivedAt", "hostname", "category", "actor", "action",
                    "object", "outcome", "provider", "channel", "eventId", "recordId", "detailsJson"));
            try (var rows = events.findBy(AuditEventSpecifications.matching(filter),
                    q -> q.sortBy(sort(filter.order(), "occurredAt")).stream())) {
                var iterator = rows.iterator();
                while (iterator.hasNext()) {
                    var entity = iterator.next();
                    var data = mapper.readTree(entity.getPayload());
                    var cells = fields(data, "id", "occurredAt", "receivedAt", "hostname", "category", "actor", "action", "object", "outcome");
                    cells.addAll(fields(data.path("source"), "provider", "channel", "eventId", "recordId"));
                    cells.add(data.path("details").toString());
                    CsvEncoder.row(writer, cells);
                    entityManager.detach(entity);
                }
            }
        });
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PreparedExport alerts(AlertQuery filter) throws IOException, NoSuchAlgorithmException {
        return prepare(writer -> {
            CsvEncoder.row(writer, List.of("id", "ruleId", "objectId", "kind", "state", "severity", "raisedAt",
                    "recoveredAt", "reason", "sourceEventId"));
            try (var rows = alerts.findBy(HistorySpecifications.alerts(filter),
                    q -> q.sortBy(sort(filter.order(), "raisedAt")).stream())) {
                var iterator = rows.iterator();
                while (iterator.hasNext()) {
                    var entity = iterator.next();
                    CsvEncoder.row(writer, fields(entity.getPayload(),
                            "id", "ruleId", "objectId", "kind", "state", "severity", "raisedAt", "recoveredAt", "reason", "sourceEventId"));
                    entityManager.detach(entity);
                }
            }
        });
    }

    private PreparedExport prepare(Content content) throws IOException, NoSuchAlgorithmException {
        Path path = spool.create();
        boolean ready = false;
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            try (var writer = new BufferedWriter(new OutputStreamWriter(
                    new DigestOutputStream(Files.newOutputStream(path), digest), StandardCharsets.UTF_8))) {
                writer.write('\ufeff');
                content.write(writer);
            }
            var result = new PreparedExport(path, Files.size(path), HexFormat.of().formatHex(digest.digest()));
            if (org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
                org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                        new org.springframework.transaction.support.TransactionSynchronization() {
                            @Override
                            public void afterCompletion(int status) {
                                if (status != STATUS_COMMITTED) {
                                    try { Files.deleteIfExists(path); }
                                    catch (IOException failure) {
                                        org.slf4j.LoggerFactory.getLogger(CsvExportService.class)
                                                .error("Temporary export cleanup failed");
                                    }
                                }
                            }
                        });
            }
            ready = true;
            return result;
        } finally {
            if (!ready) Files.deleteIfExists(path);
        }
    }

    private static List<String> fields(JsonNode data, String... names) {
        var cells = new ArrayList<String>();
        for (String name : names) cells.add(text(data.path(name)));
        return cells;
    }
    private static String text(JsonNode value) { return value.isMissingNode() || value.isNull() ? null : value.asText(); }
    private Sort sort(String order, String time) { return Sort.by(Sort.Direction.fromString(order), time, "id"); }

    private void metric(Writer writer, JsonNode sample) throws IOException {
        var values = new ArrayList<List<String>>();
        for (String name : List.of("cpuPercent", "ramPercent", "ramUsedBytes", "ramTotalBytes")) {
            values.add(Arrays.asList(name, "", text(sample.path(name)), name.endsWith("Percent") ? "percent" : "bytes"));
        }
        for (JsonNode disk : sample.path("disks")) {
            for (String name : List.of("freeBytes", "totalBytes", "freePercent")) {
                values.add(Arrays.asList("disk" + Character.toUpperCase(name.charAt(0)) + name.substring(1),
                        text(disk.path("id")), text(disk.path(name)), name.endsWith("Percent") ? "percent" : "bytes"));
            }
        }
        for (JsonNode net : sample.path("networkInterfaces")) {
            for (String name : List.of("rxBytesPerSecond", "txBytesPerSecond")) {
                values.add(Arrays.asList("network" + Character.toUpperCase(name.charAt(0)) + name.substring(1),
                        text(net.path("id")), text(net.path(name)), "bytesPerSecond"));
            }
        }
        values.sort(Comparator.comparing((List<String> row) -> row.getFirst())
                .thenComparing(row -> row.get(1), Comparator.nullsFirst(Comparator.naturalOrder())));
        for (var value : values) {
            var cells = fields(sample, "id", "measuredAt");
            cells.addAll(value);
            CsvEncoder.row(writer, cells);
        }
    }

    @FunctionalInterface
    private interface Content { void write(Writer writer) throws IOException; }
}
