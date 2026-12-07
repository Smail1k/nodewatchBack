package ru.nodewatch.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.nodewatch.audit.AuditEventCodec;
import ru.nodewatch.dto.AuditEventMessage;
import ru.nodewatch.repository.AuditEventRepository;

@Service
public class AuditEventProcessor {
    private final AuditEventRepository repository;
    private final AuditEventCodec codec;

    private final FailedLoginRuleService rules;

    private final EventRuleService eventRules;

    public AuditEventProcessor(AuditEventRepository repository, AuditEventCodec codec,
            FailedLoginRuleService rules, EventRuleService eventRules) {
        this.repository = repository;
        this.codec = codec;
        this.rules = rules;
        this.eventRules = eventRules;
    }

    /** Возврат из прокси означает завершённую транзакцию перед подтверждением Kafka offset. */
    @Transactional
    public void process(AuditEventMessage event) {
        String json = codec.encode(event);
        int inserted = repository.insertIfAbsent(event.id(), event.occurredAt(), json);
        if (inserted == 1) {
            rules.evaluate(event);
            eventRules.evaluate(event);
        }
        if (inserted == 0 && !repository.matchesPayload(event.id(), json)) {
            throw new IllegalStateException("Conflicting audit event id");
        }
    }
}
