package ru.nodewatch.controller;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import ru.nodewatch.dto.SettingsDto;
import ru.nodewatch.service.SettingsService;

@RestController
@RequestMapping("/api/v1/settings")
public class SettingsController {
    private final SettingsService settings;
    public SettingsController(SettingsService settings) { this.settings = settings; }
    @GetMapping
    public SettingsDto get() { return settings.get(); }
    @PutMapping
    public SettingsDto put(@Valid @RequestBody SettingsDto request) { return settings.replace(request); }
}
