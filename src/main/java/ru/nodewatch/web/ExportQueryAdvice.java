package ru.nodewatch.web;

import java.util.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerMapping;
import ru.nodewatch.controller.ExportController;

@ControllerAdvice(assignableTypes = ExportController.class)
public class ExportQueryAdvice {
    @ModelAttribute
    void validate(@RequestParam MultiValueMap<String, String> parameters, HttpServletRequest request) {
        var allowed = new HashSet<>(Set.of("from", "to", "order"));
        String path = String.valueOf(request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE));
        if (path.equals("/api/v1/events/export")) allowed.addAll(Set.of("category", "actor", "object", "outcome"));
        if (path.equals("/api/v1/alerts/export")) allowed.addAll(Set.of("state", "severity", "ruleId"));
        if (parameters.entrySet().stream().anyMatch(e -> !allowed.contains(e.getKey())
                || e.getValue().size() != 1 || (!Set.of("actor", "object").contains(e.getKey())
                && e.getValue().getFirst().isBlank()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }
}
