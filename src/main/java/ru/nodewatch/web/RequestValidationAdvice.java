package ru.nodewatch.web;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import ru.nodewatch.controller.AuthController;
import ru.nodewatch.controller.SettingsController;
import ru.nodewatch.controller.OverviewController;

/** Текущие методы входа и обзора не принимают query-параметры. */
@ControllerAdvice(assignableTypes = {AuthController.class, OverviewController.class, SettingsController.class})
public class RequestValidationAdvice {
    @ModelAttribute
    void rejectQueryParameters(@RequestParam Map<String, String> parameters) {
        if (!parameters.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }
}
