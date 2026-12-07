package ru.nodewatch.windows;

import java.util.List;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ru.nodewatch.service.AuditCaptureService;

@Component
@Profile("windows-collector & audit-kafka")
public class WindowsAuditReader {
    private final WindowsProbe probe;
    private final AuditCaptureService capture;
    private final WindowsAuditBatchProcessor processor;
    public WindowsAuditReader(WindowsProbe probe, AuditCaptureService capture, WindowsAuditBatchProcessor processor) {
        this.probe = probe; this.capture = capture; this.processor = processor;
    }
    @Scheduled(fixedDelay = 1000, scheduler = "windowsAuditScheduler")
    public void poll() {
        for (String channel : List.of("Security", "System", "Application")) {
            try {
                var position = capture.position(channel);
                processor.process(position, probe.audit(channel, position.recordId()));
            } catch (Exception exception) {
                // Канал из whitelist безопасен; XML, конфигурация и текст исключения не журналируются.
                LoggerFactory.getLogger(WindowsAuditReader.class).warn("Windows audit read failed for {}; checkpoint retained", channel);
            }
        }
    }
}
