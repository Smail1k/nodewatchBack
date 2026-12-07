package ru.nodewatch.controller;

import java.util.UUID;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import ru.nodewatch.dto.*;
import ru.nodewatch.service.EventReader;

@RestController
@RequestMapping("/api/v1/events")
public class EventController {
    private final EventReader reader;
    public EventController(EventReader reader) { this.reader = reader; }

    @GetMapping
    public EventPage list(@Valid @ModelAttribute EventQuery query) { return reader.list(query); }

    @GetMapping("/{id}")
    public AuditEventMessage get(@PathVariable UUID id) { return reader.get(id); }
}
