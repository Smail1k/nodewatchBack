package ru.nodewatch.windows;

import java.math.BigInteger;
import java.time.Instant;
import java.util.*;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import ru.nodewatch.domain.CounterMath;

@Component
@Profile("windows-collector")
public class WindowsMetricNormalizer {
    private final ObjectMapper mapper;
    private JsonNode previousCpu;
    private Map<String, JsonNode> previousNetworks = new HashMap<>();
    public WindowsMetricNormalizer(ObjectMapper mapper) { this.mapper = mapper; }

    public synchronized JsonNode normalize(JsonNode raw, Instant time, UUID id) {
        ObjectNode result = mapper.createObjectNode();
        result.put("id", id.toString()).put("measuredAt", time.toString());
        JsonNode cpu = raw.path("cpu");
        Double cpuPercent = previousCpu == null ? null : CounterMath.cpu(number(previousCpu.path("idle")),
                number(cpu.path("idle")), number(previousCpu.path("time")), number(cpu.path("time")));
        result.put("cpuPercent", cpuPercent);
        previousCpu = cpu.isObject() ? cpu : null;
        Long total = kib(raw.path("ram").path("totalKiB"));
        Long free = kib(raw.path("ram").path("freeKiB"));
        boolean memoryKnown = total != null && free != null && total > 0 && free <= total;
        result.put("ramTotalBytes", memoryKnown ? total : null);
        result.put("ramUsedBytes", memoryKnown ? total - free : null);
        result.put("ramPercent", memoryKnown ? 100.0 * (total - free) / total : null);
        result.putNull("disks");
        if (raw.path("disks").isArray()) {
            var disks = result.putArray("disks");
            for (var disk : raw.path("disks")) {
                if (!disk.path("id").isTextual() || disk.path("id").asText().isBlank()) continue;
                var entry = disks.addObject();
                entry.put("id", disk.path("id").asText());
                entry.set("label", disk.path("label").isTextual() ? disk.path("label") : mapper.getNodeFactory().nullNode());
                Long capacity = bytes(disk.path("totalBytes"));
                Long available = bytes(disk.path("freeBytes"));
                boolean valid = capacity != null && available != null && capacity > 0 && available <= capacity;
                entry.put("totalBytes", valid ? capacity : null).put("freeBytes", valid ? available : null);
                entry.put("freePercent", valid ? 100.0 * available / capacity : null);
            }
        }
        result.putNull("networkInterfaces");
        var next = new HashMap<String, JsonNode>();
        if (raw.path("networks").isArray()) {
            var networks = result.putArray("networkInterfaces");
            for (var net : raw.path("networks")) {
                String key = net.path("id").asText("");
                if (key.isBlank()) continue;
                var entry = networks.addObject();
                entry.put("id", key);
                entry.set("label", net.path("label").isTextual() ? net.path("label") : mapper.getNodeFactory().nullNode());
                var old = previousNetworks.get(key);
                boolean sameFrequency = old != null && old.path("frequency").equals(net.path("frequency"));
                for (String counter : List.of("received", "sent")) {
                    Double rate = !sameFrequency ? null : CounterMath.rate(number(old.path(counter)),
                            number(net.path(counter)), number(old.path("time")), number(net.path("time")), number(net.path("frequency")));
                    entry.put(counter.equals("received") ? "rxBytesPerSecond" : "txBytesPerSecond", rate);
                }
                next.put(key, net);
            }
        }
        previousNetworks = next;
        return result;
    }

    public synchronized void reset() { previousCpu = null; previousNetworks.clear(); }
    private static BigInteger number(JsonNode node) {
        if (node.isNull() || node.isMissingNode()) return null;
        try { var value = new BigInteger(node.asText()); return value.signum() < 0 ? null : value; }
        catch (NumberFormatException exception) { return null; }
    }
    private static Long bytes(JsonNode node) {
        try { var value = number(node); return value == null ? null : value.longValueExact(); }
        catch (ArithmeticException exception) { return null; }
    }
    private static Long kib(JsonNode node) {
        Long value = bytes(node);
        try { return value == null ? null : Math.multiplyExact(value, 1024); }
        catch (ArithmeticException exception) { return null; }
    }
}
