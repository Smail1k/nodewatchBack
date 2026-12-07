package ru.nodewatch.controller;

import java.util.UUID;
import jakarta.validation.Valid;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.web.bind.annotation.*;
import ru.nodewatch.dto.*;
import ru.nodewatch.service.HistoryReader;

@RestController
@RequestMapping("/api/v1")
public class HistoryController {
    private final HistoryReader reader;
    public HistoryController(HistoryReader reader) { this.reader = reader; }

    @GetMapping("/metrics/history")
    public MetricPage metrics(@Valid @ModelAttribute PeriodQuery query) { return reader.metrics(query); }
    @GetMapping("/alerts")
    public AlertPage alerts(@Valid @ModelAttribute AlertQuery query) { return reader.alerts(query); }
    @GetMapping("/alerts/{id}")
    public JsonNode alert(@PathVariable UUID id) { return reader.alert(id); }
}
