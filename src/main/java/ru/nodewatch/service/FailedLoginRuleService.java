package ru.nodewatch.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ru.nodewatch.domain.FailedLoginWindow;
import ru.nodewatch.dto.AuditEventMessage;
import ru.nodewatch.dto.RuleSettings;
import ru.nodewatch.entity.FailedLoginStateId;
import ru.nodewatch.entity.StoredAlert;
import ru.nodewatch.repository.FailedLoginStateRepository;
import ru.nodewatch.repository.StoredAlertRepository;

@Service
public class FailedLoginRuleService {
    private final SettingsService settings;
    private final FailedLoginStateRepository states;
    private final StoredAlertRepository alerts;
    private final ObjectMapper mapper;

    public FailedLoginRuleService(SettingsService settings, FailedLoginStateRepository states,
            StoredAlertRepository alerts, ObjectMapper mapper) {
        this.settings = settings; this.states = states; this.alerts = alerts; this.mapper = mapper;
    }

    /** Вызывается только после первой вставки уникального события, внутри той же транзакции. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void evaluate(AuditEventMessage event) {
        if (event.category() != AuditEventMessage.Category.AUTHENTICATION
                || event.outcome() != AuditEventMessage.Outcome.FAILURE
                || !"Security".equals(event.source().channel()) || !Integer.valueOf(4625).equals(event.source().eventId())
                || !"Microsoft-Windows-Security-Auditing".equals(event.source().provider())) return;
        String target = event.details().get("targetAccount");
        if (target == null || target.isBlank() || "-".equals(target.trim())) return;
        String canonical = target.strip().toLowerCase(Locale.ROOT);
        String objectId = accountId(canonical);
        for (var rule : settings.getForEvaluation().rules().stream()
                .filter(r -> Boolean.TRUE.equals(r.enabled()) && r.kind() == RuleSettings.Kind.FAILED_LOGINS)
                .sorted(Comparator.comparing(r -> r.id().toString())).toList()) {
            states.ensure(rule.id(), objectId);
            var stored = states.lockState(new FailedLoginStateId(rule.id(), objectId)).orElseThrow();
            // Позднее событие остаётся в аудите, но не изменяет окно или watermark.
            if (stored.getProcessedAt() != null && event.occurredAt().isBefore(stored.getProcessedAt())) continue;
            var times = new ArrayList<Instant>();
            if (stored.sameParameters(rule.count(), rule.windowSeconds())) {
                stored.getAttempts().forEach(t -> times.add(Instant.parse(t.asText())));
            }
            var before = new FailedLoginWindow(stored.getProcessedAt(), stored.getRaisedAt(), times);
            var after = before.accept(event.occurredAt(), rule.count(), rule.windowSeconds());
            // Один и тот же timestamp допустим у разных попыток; cooldown предотвращает повторный EVENT.
            boolean raised = after.raisedAt() != null && !after.raisedAt().equals(before.raisedAt());
            if (raised) {
                UUID id = UUID.randomUUID();
                var payload = mapper.createObjectNode();
                payload.put("id", id.toString()).put("ruleId", rule.id().toString()).put("objectId", objectId)
                        .put("kind", "EVENT").put("state", "EVENT").put("severity", rule.severity().name())
                        .put("raisedAt", event.occurredAt().toString()).putNull("recoveredAt")
                        .put("reason", "FAILED_LOGINS: " + canonical).put("sourceEventId", event.id().toString());
                alerts.save(StoredAlert.event(id, rule.id(), objectId, event.occurredAt(), payload));
            }
            var values = mapper.createArrayNode();
            after.attempts().forEach(t -> values.add(t.toString()));
            stored.store(after.processedAt(), after.raisedAt(), values, rule.count(), rule.windowSeconds());
        }
    }

    private String accountId(String value) {
        try {
            return "account:" + HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
