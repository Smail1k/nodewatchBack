package ru.nodewatch.windows;

import java.time.Instant;
import java.util.UUID;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Фикстуры нормализатора, не измерения Mac или Windows. */
class WindowsMetricNormalizerTest {
    @Test
    void firstResetAndReappearingInterfacesAreUnknown() throws Exception {
        var mapper = new ObjectMapper();
        var normalizer = new WindowsMetricNormalizer(mapper);
        var raw = mapper.readTree("""
                {"cpu":{"idle":"10","time":"100"},"ram":{"totalKiB":"1024","freeKiB":"256"},
                 "disks":[],"networks":[{"id":"nic","label":"fixture","received":"100","sent":"0","time":"10","frequency":"10"}]}
                """);
        var first = normalizer.normalize(raw, Instant.EPOCH, UUID.randomUUID());
        assertTrue(first.path("cpuPercent").isNull());
        assertEquals(75.0, first.path("ramPercent").asDouble());
        assertEquals(1048576, first.path("ramTotalBytes").asLong());
        assertTrue(first.path("networkInterfaces").get(0).path("rxBytesPerSecond").isNull());
        var next = mapper.readTree(raw.toString().replace("\"100\",\"sent\"", "\"200\",\"sent\"")
                .replace("\"time\":\"10\"", "\"time\":\"20\""));
        assertEquals(100.0, normalizer.normalize(next, Instant.EPOCH.plusSeconds(1), UUID.randomUUID())
                .path("networkInterfaces").get(0).path("rxBytesPerSecond").asDouble());
        normalizer.normalize(mapper.readTree("{\"networks\":[]}"), Instant.EPOCH.plusSeconds(2), UUID.randomUUID());
        assertTrue(normalizer.normalize(next, Instant.EPOCH.plusSeconds(3), UUID.randomUUID())
                .path("networkInterfaces").get(0).path("rxBytesPerSecond").isNull());
        normalizer.reset();
        assertTrue(normalizer.normalize(next, Instant.EPOCH.plusSeconds(4), UUID.randomUUID()).path("cpuPercent").isNull());
    }
}
