package ru.nodewatch.audit;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;
import jakarta.validation.Validator;
import org.springframework.stereotype.Component;
import ru.nodewatch.dto.AuditEventMessage;

@Component
public class AuditEventCodec {
    private final ObjectMapper mapper;
    private final ObjectReader reader;
    private final Validator validator;

    public AuditEventCodec(ObjectMapper mapper, Validator validator) {
        this.mapper = mapper;
        this.reader = mapper.readerFor(AuditEventMessage.class)
                .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
        this.validator = validator;
    }

    public String encode(AuditEventMessage event) {
        validate(event);
        try {
            return mapper.writeValueAsString(event);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Cannot serialize audit event");
        }
    }

    public AuditEventMessage decode(String json) {
        if (json == null) {
            throw new IllegalArgumentException("Missing audit event");
        }
        try {
            AuditEventMessage event = reader.readValue(json);
            validate(event);
            return event;
        } catch (JsonProcessingException exception) {
            // Исключение Jackson может содержать исходный текст: не передаём его в журнал.
            throw new IllegalArgumentException("Invalid audit event JSON");
        }
    }

    private void validate(AuditEventMessage event) {
        if (event == null || !validator.validate(event).isEmpty()) {
            throw new IllegalArgumentException("Invalid audit event fields");
        }
    }
}
