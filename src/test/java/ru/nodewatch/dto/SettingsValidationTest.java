package ru.nodewatch.dto;

import java.util.List;
import java.util.UUID;
import jakarta.validation.Validation;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SettingsValidationTest {
    private SettingsDto settings(List<RuleSettings> rules) {
        return new SettingsDto(0L, 5, 10, 30, 90, 90, List.of(), List.of(), List.of(), rules);
    }
    @Test
    void semanticChecksDoNotLeakIntoContractAndRulesAreValidated() throws Exception {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            var initial = settings(List.of());
            assertTrue(validator.validate(initial).isEmpty());
            var json = new ObjectMapper().valueToTree(initial);
            assertEquals(10, json.size());
            assertFalse(json.has("consistent"));
            var bad = new RuleSettings(UUID.randomUUID(), RuleSettings.Kind.CPU_HIGH, true,
                    RuleSettings.Severity.WARNING, List.of(), 90.0, null, null, null);
            assertFalse(validator.validate(settings(List.of(bad))).isEmpty());
            var good = new RuleSettings(bad.id(), bad.kind(), true, bad.severity(), List.of(), 90.0, 60, null, null);
            assertTrue(validator.validate(settings(List.of(good))).isEmpty());
            assertFalse(validator.validate(settings(List.of(good, good))).isEmpty());
        }
    }
    @Test
    void selectedObjectRulesAllowDisabledPlaceholdersOnly() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            for (var kind : List.of(RuleSettings.Kind.DISK_LOW, RuleSettings.Kind.SERVICE_STOPPED,
                    RuleSettings.Kind.FILE_CHANGED, RuleSettings.Kind.REGISTRY_CHANGED)) {
                Double threshold = kind == RuleSettings.Kind.DISK_LOW ? 10.0 : null;
                var disabled = new RuleSettings(UUID.randomUUID(), kind, false, RuleSettings.Severity.WARNING,
                        List.of(), threshold, null, null, null);
                assertTrue(validator.validate(settings(List.of(disabled))).isEmpty(), kind.name());
                var enabled = new RuleSettings(disabled.id(), kind, true, disabled.severity(),
                        List.of(), threshold, null, null, null);
                assertFalse(validator.validate(settings(List.of(enabled))).isEmpty(), kind.name());
            }
        }
    }
    @Test
    void initialRulesExampleContainsEveryKindAndIsValid() throws Exception {
        var mapper = new ObjectMapper();
        var json = mapper.readTree(java.nio.file.Path.of("docs/api/examples/settings-initial.json").toFile());
        var dto = mapper.treeToValue(json, SettingsDto.class);
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            assertTrue(factory.getValidator().validate(dto).isEmpty());
        }
        assertEquals(java.util.EnumSet.allOf(RuleSettings.Kind.class), dto.rules().stream()
                .map(RuleSettings::kind).collect(java.util.stream.Collectors.toSet()));
    }

}
