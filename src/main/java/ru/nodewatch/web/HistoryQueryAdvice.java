package ru.nodewatch.web;

import java.util.Set;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerMapping;
import ru.nodewatch.controller.HistoryController;

@ControllerAdvice(assignableTypes = HistoryController.class)
public class HistoryQueryAdvice {
    @ModelAttribute
    void validate(@RequestParam MultiValueMap<String, String> parameters, HttpServletRequest request) {
        String path = String.valueOf(request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE));
        Set<String> allowed = switch (path) {
            case "/api/v1/metrics/history" -> Set.of("from", "to", "page", "size", "order");
            case "/api/v1/alerts" -> Set.of("from", "to", "page", "size", "order", "state", "severity", "ruleId");
            default -> Set.of();
        };
        if (parameters.entrySet().stream().anyMatch(e -> !allowed.contains(e.getKey())
                || e.getValue().size() != 1 || e.getValue().getFirst().isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }
}
