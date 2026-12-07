package ru.nodewatch.service;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.nodewatch.audit.AuditEventCodec;
import ru.nodewatch.dto.*;
import ru.nodewatch.repository.*;

/** Сначала надёжное сохранение envelope+checkpoint; отправка брокеру выполняется отдельно. */
@Service
public class AuditCaptureService {
    private final AuditCaptureStateRepository states;
    private final AuditOutboxRepository outbox;
    private final AuditEventCodec codec;
    private final ObjectMapper mapper;
    private final Clock clock;
    public AuditCaptureService(AuditCaptureStateRepository states, AuditOutboxRepository outbox,
            AuditEventCodec codec, ObjectMapper mapper, Clock clock) {
        this.states = states; this.outbox = outbox; this.codec = codec; this.mapper = mapper; this.clock = clock;
    }

    @Transactional
    public AuditCapturePosition position(String channel) {
        // Валидация whitelist до обращения к БД.
        new AuditCapturePosition(channel, UUID.randomUUID(), 0, null, 0);
        var state = states.lockState().orElseThrow();
        ObjectNode checkpoints = (ObjectNode) state.getCheckpoints().deepCopy();
        if (!checkpoints.has(channel)) {
            var initial = mapper.createObjectNode().put("epoch", UUID.randomUUID().toString())
                    .put("recordId", 0).putNull("fingerprint").put("gaps", 0);
            checkpoints.set(channel, initial);
            state.replace(checkpoints);
            states.flush();
        }
        return position(channel, checkpoints.path(channel), state.getRevision());
    }

    @Transactional
    public void stage(AuditCapturePosition expected, AuditCapturePosition next,
            List<AuditEventMessage> messages, String gapReason) {
        if (!expected.channel().equals(next.channel()) || messages.size() > 64
                || (expected.epoch().equals(next.epoch()) && next.recordId() < expected.recordId())
                || (!expected.epoch().equals(next.epoch()) && (gapReason == null || gapReason.isBlank()))) {
            throw new IllegalArgumentException("Invalid audit batch");
        }
        var state = states.lockState().orElseThrow();
        var old = state.getCheckpoints().path(expected.channel());
        if (state.getRevision() != expected.revision()
                || !expected.equals(position(expected.channel(), old, state.getRevision()))) {
            throw new OptimisticLockingFailureException("Audit checkpoint changed");
        }
        if (outbox.count() + messages.size() > 10000) throw new IllegalStateException("Audit outbox capacity reached");
        int bytes = 0;
        for (var event : messages) {
            if (!expected.channel().equals(event.source().channel())) throw new IllegalArgumentException("Audit channel mismatch");
            String json = codec.encode(event);
            int length = json.getBytes(StandardCharsets.UTF_8).length;
            bytes = Math.addExact(bytes, length);
            if (length > 256 * 1024 || bytes > 1024 * 1024) throw new IllegalArgumentException("Audit batch size exceeded");
            if (outbox.insertIfAbsent(event.id(), json, clock.instant()) == 0
                    && !outbox.matches(event.id(), json)) {
                throw new IllegalStateException("Conflicting outbox event id");
            }
        }
        ObjectNode checkpoints = (ObjectNode) state.getCheckpoints().deepCopy();
        var cursor = mapper.createObjectNode().put("epoch", next.epoch().toString())
                .put("recordId", next.recordId()).put("fingerprint", next.fingerprint())
                .put("gaps", old.path("gaps").asLong() + (gapReason == null ? 0 : 1));
        // Только машинный код причины: содержимое XML и пользовательские значения здесь не сохраняются.
        if (gapReason != null) {
            if (!Set.of("LOG_CLEARED", "ANCHOR_CHANGED", "RECORDS_OVERWRITTEN").contains(gapReason)) {
                throw new IllegalArgumentException("Unknown audit gap");
            }
            cursor.put("lastGap", gapReason).put("lastGapAt", clock.instant().toString());
        } else {
            if (old.has("lastGap")) cursor.set("lastGap", old.get("lastGap"));
            if (old.has("lastGapAt")) cursor.set("lastGapAt", old.get("lastGapAt"));
        }
        checkpoints.set(expected.channel(), cursor);
        state.replace(checkpoints);
        // Ошибка вставки или optimistic version откатывает и checkpoint, и все envelope.
        states.flush();
    }

    private AuditCapturePosition position(String channel, JsonNode value, long revision) {
        return new AuditCapturePosition(channel, UUID.fromString(value.path("epoch").asText()),
                value.path("recordId").asLong(), value.path("fingerprint").isNull()
                ? null : value.path("fingerprint").asText(), revision);
    }
}
