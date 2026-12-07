package ru.nodewatch.windows;

import java.time.Clock;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ru.nodewatch.service.WindowsObservationWriter;

@Component
@Profile("windows-collector")
public class WindowsCollector {
    private final WindowsProbe probe;
    private final WindowsMetricNormalizer normalizer;
    private final WindowsObservationWriter writer;
    private final Clock clock;
    public WindowsCollector(WindowsProbe probe, WindowsMetricNormalizer normalizer,
            WindowsObservationWriter writer, Clock clock) {
        this.probe = probe; this.normalizer = normalizer; this.writer = writer; this.clock = clock;
    }
    @Scheduled(fixedRate = 5000, scheduler = "windowsCollectorScheduler")
    public void metrics() {
        try {
            var raw = probe.metrics();
            var sample = normalizer.normalize(raw, clock.instant().truncatedTo(java.time.temporal.ChronoUnit.MICROS), UUID.randomUUID());
            boolean observed = sample.hasNonNull("cpuPercent") || sample.hasNonNull("ramTotalBytes")
                    || sample.hasNonNull("disks") || sample.hasNonNull("networkInterfaces");
            if (!observed) return;
            writer.metrics(sample, raw.path("hostname").asText(null));
        } catch (Exception exception) {
            normalizer.reset();
            org.slf4j.LoggerFactory.getLogger(WindowsCollector.class).warn("Windows metric observation failed; no replacement sample stored");
        }
    }
    @Scheduled(fixedRate = 10000, scheduler = "windowsCollectorScheduler")
    public void services() {
        try { writer.services(probe.services(), clock.instant()); }
        catch (Exception exception) {
            org.slf4j.LoggerFactory.getLogger(WindowsCollector.class).warn("Windows service observation failed; previous timestamp retained");
        }
    }
}
