package ru.nodewatch.service;

import java.time.Clock;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.nodewatch.dto.SettingsDto;
import ru.nodewatch.entity.MonitoringSettings;
import ru.nodewatch.repository.MonitoringSettingsRepository;

@Service
public class SettingsService {
    private final MonitoringSettingsRepository repository;
    private final ObjectMapper mapper;
    private final Clock clock;
    private final ru.nodewatch.repository.ThresholdStateRepository states;
    private final ru.nodewatch.repository.FailedLoginStateRepository failedLogins;
    public SettingsService(MonitoringSettingsRepository repository, ObjectMapper mapper, Clock clock, ru.nodewatch.repository.ThresholdStateRepository states, ru.nodewatch.repository.FailedLoginStateRepository failedLogins) {
        this.repository = repository;
        this.mapper = mapper;
        this.clock = clock; this.states = states; this.failedLogins = failedLogins;
    }

    @Transactional(readOnly = true)
    public SettingsDto get() { return dto(current()); }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    public SettingsDto getForEvaluation() {
        return dto(repository.lockForEvaluation().orElseThrow());
    }

    @Transactional
    public SettingsDto replace(SettingsDto request) {
        var current = current();
        if (!current.getRevision().equals(request.revision())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        var previous = dto(current);
        current.replaceConfiguration(mapper.valueToTree(request.withRevision(request.revision() + 1)), clock.instant());
        var saved = dto(repository.saveAndFlush(current));
        for (var old : previous.rules()) {
            var next = saved.rules().stream().filter(r -> r.id().equals(old.id())).findFirst();
            boolean toggled = next.isEmpty() || !next.get().enabled().equals(old.enabled());
            if (toggled) states.resetPending(old.id());
            if (toggled || !java.util.Objects.equals(next.get().count(), old.count())
                    || !java.util.Objects.equals(next.get().windowSeconds(), old.windowSeconds())) {
                failedLogins.resetWindow(old.id());
            }
        }
        return saved;
    }

    private MonitoringSettings current() {
        return repository.findById((short) 1)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE));
    }

    private SettingsDto dto(MonitoringSettings value) {
        return mapper.convertValue(value.getConfiguration(), SettingsDto.class).withRevision(value.getRevision());
    }
}
