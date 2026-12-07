package ru.nodewatch.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ru.nodewatch.dto.*;
import ru.nodewatch.entity.StoredAlert;
import ru.nodewatch.repository.StoredAlertRepository;

/** Событийные правила создают факт EVENT без фиктивного восстановления и без чтения секретных значений. */
@Service
public class EventRuleService {
    private final SettingsService settings;
    private final StoredAlertRepository alerts;
    private final ObjectMapper mapper;
    public EventRuleService(SettingsService settings, StoredAlertRepository alerts, ObjectMapper mapper) {
        this.settings = settings; this.alerts = alerts; this.mapper = mapper;
    }
    @Transactional(propagation = Propagation.MANDATORY)
    public void evaluate(AuditEventMessage event) {
        boolean security = "Security".equals(event.source().channel());
        boolean auditing = "Microsoft-Windows-Security-Auditing".equals(event.source().provider());
        boolean eventlog = "Microsoft-Windows-Eventlog".equalsIgnoreCase(event.source().provider());
        if (!security || (!auditing && !eventlog) || event.outcome() == AuditEventMessage.Outcome.FAILURE) return;
        int id = event.source().eventId() == null ? -1 : event.source().eventId();
        for (var rule : settings.getForEvaluation().rules().stream().filter(r -> Boolean.TRUE.equals(r.enabled()))
                .sorted(Comparator.comparing(r -> r.id().toString())).toList()) {
            String object = null;
            boolean matches = false;
            switch (rule.kind()) {
                case ADMIN_RIGHTS_GRANTED -> {
                    matches = auditing && id == 4732 && "S-1-5-32-544".equals(event.details().get("TargetSid"));
                    object = event.details().get("MemberSid");
                }
                case AUDIT_TAMPERED -> matches = (auditing && id == 4719) || (eventlog && id == 1102);
                case DEVICE_CONNECTED -> {
                    matches = auditing && id == 6416;
                    object = event.details().get("DeviceId");
                }
                case REGISTRY_CHANGED, FILE_CHANGED -> {
                    String observed = event.details().get("ObjectName");
                    boolean registry = rule.kind() == RuleSettings.Kind.REGISTRY_CHANGED;
                    boolean signal = auditing && event.outcome() == AuditEventMessage.Outcome.SUCCESS
                            && (registry ? id == 4657 : id == 4663 && writeAccess(event.details().get("AccessMask")));
                    if (signal && observed != null) {
                        for (String selected : rule.objectIds()) {
                            String target = registry ? registryPath(selected) : path(selected);
                            String actual = registry ? registryPath(observed) : path(observed);
                            if (actual.equals(target) || (registry && actual.startsWith(target + "\\"))) {
                                matches = true; object = selected; break;
                            }
                        }
                    }
                }
                default -> { }
            }
            if (matches) raise(rule, event, object);
        }
    }
    private boolean writeAccess(String value) {
        try {
            if (value == null || !value.matches("0[xX][0-9a-fA-F]+")) return false;
            // WriteData/AppendData/DELETE — использованные права, не доказанный diff содержимого.
            return new java.math.BigInteger(value.substring(2), 16).and(java.math.BigInteger.valueOf(0x10006)).signum() != 0;
        } catch (NumberFormatException exception) { return false; }
    }
    private String path(String value) { return value.replace('/', '\\').toLowerCase(Locale.ROOT); }
    private String registryPath(String value) {
        String key = path(value);
        if (key.startsWith("hklm\\")) key = "\\registry\\machine\\" + key.substring(5);
        if (key.startsWith("hkey_local_machine\\")) key = "\\registry\\machine\\" + key.substring(19);
        if (key.startsWith("hku\\")) key = "\\registry\\user\\" + key.substring(4);
        if (key.startsWith("hkey_users\\")) key = "\\registry\\user\\" + key.substring(11);
        // HKCU нельзя привязать к пользователю без подтверждённого SID; такой alias не домысливается.
        return key.endsWith("\\") ? key.substring(0, key.length() - 1) : key;
    }
    private void raise(RuleSettings rule, AuditEventMessage source, String object) {
        UUID id = UUID.randomUUID();
        String reason = rule.kind().name() + (object == null ? "" : ": " + object);
        if (rule.kind() == RuleSettings.Kind.FILE_CHANGED) reason += " (доступ с правом записи/удаления; изменение содержимого не доказано)";
        if (object != null && object.length() > 255) {
            try {
                object = "object:" + HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                        .digest(object.getBytes(StandardCharsets.UTF_8)));
            } catch (java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
        }
        var payload = mapper.createObjectNode();
        payload.put("id", id.toString()).put("ruleId", rule.id().toString()).put("objectId", object)
                .put("kind", "EVENT").put("state", "EVENT").put("severity", rule.severity().name())
                .put("raisedAt", source.occurredAt().toString()).putNull("recoveredAt").put("reason", reason)
                .put("sourceEventId", source.id().toString());
        alerts.save(StoredAlert.event(id, rule.id(), object, source.occurredAt(), payload));
    }
}
