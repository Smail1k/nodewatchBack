package ru.nodewatch.service;

import java.time.Clock;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.nodewatch.audit.AuditEventCodec;
import ru.nodewatch.dto.*;
import ru.nodewatch.repository.AuditEventRepository;
import ru.nodewatch.repository.AuditEventSpecifications;

@Service
@Transactional(readOnly = true)
public class EventReader {
    private final AuditEventRepository repository;
    private final AuditEventCodec codec;
    private final Clock clock;

    public EventReader(AuditEventRepository repository, AuditEventCodec codec, Clock clock) {
        this.repository = repository;
        this.codec = codec;
        this.clock = clock;
    }

    public EventPage list(EventQuery filter) {
        var direction = Sort.Direction.fromString(filter.order());
        var pageable = PageRequest.of(filter.page(), filter.size(), Sort.by(direction, "occurredAt", "id"));
        var page = repository.findAll(AuditEventSpecifications.matching(filter), pageable);
        return new EventPage(clock.instant(), page.getContent().stream()
                .map(event -> codec.decode(event.getPayload())).toList(),
                filter.page(), filter.size(), page.getTotalElements());
    }

    public AuditEventMessage get(UUID id) {
        return repository.findById(id).map(event -> codec.decode(event.getPayload()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
