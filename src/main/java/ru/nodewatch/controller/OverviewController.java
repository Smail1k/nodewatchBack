package ru.nodewatch.controller;

import org.springframework.web.bind.annotation.*;
import ru.nodewatch.dto.LatestMetricsResponse;
import ru.nodewatch.dto.OverviewResponse;
import ru.nodewatch.service.OverviewReader;

@RestController
@RequestMapping("/api/v1")
public class OverviewController {
    private final OverviewReader reader;
    public OverviewController(OverviewReader reader) { this.reader = reader; }

    @GetMapping("/overview")
    public OverviewResponse overview() { return reader.overview(); }

    @GetMapping("/metrics/latest")
    public LatestMetricsResponse latest() { return reader.latest(); }
}
