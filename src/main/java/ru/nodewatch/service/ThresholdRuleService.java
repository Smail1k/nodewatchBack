package ru.nodewatch.service;

import java.time.*;
import java.util.*;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import ru.nodewatch.domain.*;
import ru.nodewatch.dto.RuleSettings;
import ru.nodewatch.entity.*;
import ru.nodewatch.repository.*;

@Service
public class ThresholdRuleService {
    private final SettingsService settings;
    private final ThresholdStateRepository states;
    private final StoredAlertRepository alerts;
    private final ObjectMapper mapper;
    public ThresholdRuleService(SettingsService settings, ThresholdStateRepository states,
            StoredAlertRepository alerts, ObjectMapper mapper) {
        this.settings = settings; this.states = states; this.alerts = alerts; this.mapper = mapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void evaluate(JsonNode sample) {
        Instant time = Instant.parse(sample.path("measuredAt").asText());
        for (var rule : rules()) {
            if (rule.kind() == RuleSettings.Kind.CPU_HIGH || rule.kind() == RuleSettings.Kind.RAM_HIGH) {
                String object = rule.kind() == RuleSettings.Kind.CPU_HIGH ? "cpu" : "ram";
                Double value = number(sample.path(object.equals("cpu") ? "cpuPercent" : "ramPercent"));
                apply(rule, object, time, value, null);
            } else if (rule.kind() == RuleSettings.Kind.DISK_LOW) {
                var disks = new HashMap<String, JsonNode>();
                sample.path("disks").forEach(disk -> disks.put(disk.path("id").asText(), disk));
                for (String id : rule.objectIds().stream().sorted().toList()) {
                    Double free = disks.containsKey(id) ? number(disks.get(id).path("freePercent")) : null;
                    apply(rule, id, time, null, free == null ? null : free < rule.threshold());
                }
            }
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void services(JsonNode snapshot, Instant time) {
        var observations = new HashMap<String, String>();
        snapshot.path("services").forEach(item -> observations.put(
                item.path("name").asText().toLowerCase(Locale.ROOT), item.path("state").asText()));
        for (var rule : rules()) if (rule.kind() == RuleSettings.Kind.SERVICE_STOPPED) {
            for (String name : rule.objectIds().stream().sorted().toList()) {
                String id = name.toLowerCase(Locale.ROOT);
                String state = observations.get(id);
                Boolean abnormal = "Stopped".equals(state) ? true : "Running".equals(state) ? false : null;
                apply(rule, id, time, null, abnormal);
            }
        }
    }

    private List<RuleSettings> rules() {
        return settings.getForEvaluation().rules().stream().filter(r -> Boolean.TRUE.equals(r.enabled()))
                .sorted(Comparator.comparing(r -> r.id().toString())).toList();
    }
    private Double number(JsonNode node) {
        if (!node.isNumber()) return null;
        double value = node.doubleValue();
        return Double.isFinite(value) && value >= 0 && value <= 100 ? value : null;
    }
    private void apply(RuleSettings rule, String object, Instant time, Double percent, Boolean abnormal) {
        boolean immediate = rule.kind() == RuleSettings.Kind.DISK_LOW || rule.kind() == RuleSettings.Kind.SERVICE_STOPPED;
        double threshold = rule.threshold() == null ? 0 : rule.threshold();
        int duration = rule.durationSeconds() == null ? 0 : rule.durationSeconds();
        states.ensure(rule.id(), object);
        var stored = states.lockState(new ThresholdStateId(rule.id(), object)).orElseThrow();
        var active = alerts.findByRuleIdAndObjectIdAndState(rule.id(), object, "ACTIVE");
        var state = stored.state(threshold, duration);
        if (state.lastProcessedAt() == null && active.isPresent()) state = new ThresholdState(null, null, null, true);
        else if (state.active() != active.isPresent()) throw new IllegalStateException("Threshold state mismatch");
        var decision = immediate ? ImmediateRuleEvaluator.evaluate(state, time, abnormal)
                : ThresholdEvaluator.evaluate(state, time, percent, threshold, Duration.ofSeconds(duration));
        if (decision.action() == ThresholdDecision.Action.RAISE) {
            UUID id = UUID.randomUUID();
            ObjectNode payload = mapper.createObjectNode();
            payload.put("id", id.toString()).put("ruleId", rule.id().toString()).put("objectId", object)
                    .put("kind", "THRESHOLD").put("state", "ACTIVE").put("severity", rule.severity().name())
                    .put("raisedAt", time.toString()).putNull("recoveredAt")
                    .put("reason", rule.kind().name() + ": " + object).putNull("sourceEventId");
            alerts.save(new StoredAlert(id, rule.id(), object, time, payload));
        } else if (decision.action() == ThresholdDecision.Action.RECOVER) {
            var alert = active.orElseThrow();
            ObjectNode payload = (ObjectNode) alert.getPayload().deepCopy();
            payload.put("state", "RECOVERED").put("recoveredAt", time.toString());
            alert.recover(time, payload);
        }
        stored.store(decision.state(), threshold, duration);
    }
}
