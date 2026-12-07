package ru.nodewatch.audit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import jakarta.validation.Validation;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import ru.nodewatch.dto.AuditEventMessage;
import ru.nodewatch.dto.AuditEventSource;
import static org.junit.jupiter.api.Assertions.*;

class AuditEventCodecTest {
    static AuditEventMessage event() {
        Map<String, String> details = new LinkedHashMap<>();
        details.put("unconfirmed", null);
        return new AuditEventMessage(UUID.randomUUID(), Instant.parse("2026-11-23T09:00:00Z"),
                Instant.parse("2026-11-23T09:00:01Z"), AuditEventMessage.Category.DEVICE_CONNECTION,
                null, "device connected", null, AuditEventMessage.Outcome.UNKNOWN,
                new AuditEventSource("test-fixture", null, null, null), details, null);
    }

    @Test
    void roundTripPreservesUnknownFieldsAndUtcTime() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var mapper = new ObjectMapper().findAndRegisterModules()
                    .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
            var codec = new AuditEventCodec(mapper, factory.getValidator());
            var event = event();
            String json = codec.encode(event);
            assertEquals(event, codec.decode(json));
            assertTrue(json.contains("2026-11-23T09:00:00Z"));
            assertFalse(event.toString().contains(event.action()));
        }
    }

    @Test
    void rejectsInvalidMissingAndUnexpectedFieldsWithoutEchoingPayload() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var mapper = new ObjectMapper().findAndRegisterModules();
            var codec = new AuditEventCodec(mapper, factory.getValidator());
            String json = codec.encode(event());
            assertThrows(IllegalArgumentException.class, () -> codec.decode(null));
            assertThrows(IllegalArgumentException.class, () -> codec.decode("null"));
            assertThrows(IllegalArgumentException.class, () -> codec.decode("{}"));
            assertThrows(IllegalArgumentException.class,
                    () -> codec.decode(json.replace("DEVICE_CONNECTION", "INVENTED")));
            assertThrows(IllegalArgumentException.class,
                    () -> codec.decode(json.replace("\"actor\":null,", "")));
            assertThrows(IllegalArgumentException.class,
                    () -> codec.decode(json.replace("\"provider\":\"test-fixture\"", "\"provider\":\"\"")));
            var error = assertThrows(IllegalArgumentException.class,
                    () -> codec.decode("{\"unexpected\":\"sensitive-test-fixture\"}"));
            assertFalse(error.getMessage().contains("sensitive-test-fixture"));
            assertNull(error.getCause());
        }
    }
}
