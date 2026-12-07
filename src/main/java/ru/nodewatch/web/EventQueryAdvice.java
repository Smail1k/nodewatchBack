package ru.nodewatch.web;

import java.util.Set;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerMapping;
import ru.nodewatch.controller.EventController;

@ControllerAdvice(assignableTypes = EventController.class)
public class EventQueryAdvice {
    private static final Set<String> ALLOWED = Set.of("from", "to", "category", "actor", "object",
            "outcome", "page", "size", "order");

    @ModelAttribute
    void validateParameters(@RequestParam MultiValueMap<String, String> parameters,
            HttpServletRequest request) {
        boolean list = "/api/v1/events".equals(request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE));
        if ((!list && !parameters.isEmpty()) || parameters.entrySet().stream()
                .anyMatch(entry -> !ALLOWED.contains(entry.getKey()) || entry.getValue().size() != 1
                        || (Set.of("category", "outcome", "order", "page", "size").contains(entry.getKey())
                        && entry.getValue().getFirst().isBlank()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }
}
