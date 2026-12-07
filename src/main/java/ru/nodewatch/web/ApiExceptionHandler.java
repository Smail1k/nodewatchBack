package ru.nodewatch.web;

import org.springframework.dao.DataAccessException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import ru.nodewatch.dto.ErrorResponse;

@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler({org.springframework.validation.BindException.class,
            org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class,
            HttpMessageNotReadableException.class})
    ResponseEntity<ErrorResponse> invalid(Exception exception) {
        return error(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Invalid request");
    }
    @ExceptionHandler(org.springframework.web.server.ResponseStatusException.class)
    ResponseEntity<ErrorResponse> invalidParameters(org.springframework.web.server.ResponseStatusException exception) {
        HttpStatus status = HttpStatus.valueOf(exception.getStatusCode().value());
        String code = switch (status) {
            case NOT_FOUND -> "NOT_FOUND";
            case CONFLICT -> "REVISION_CONFLICT";
            case SERVICE_UNAVAILABLE -> "UNAVAILABLE";
            default -> "VALIDATION_ERROR";
        };
        return error(status, code, "Request could not be completed");
    }
    @ExceptionHandler(org.springframework.dao.OptimisticLockingFailureException.class)
    ResponseEntity<ErrorResponse> conflict(Exception exception) {
        return error(HttpStatus.CONFLICT, "REVISION_CONFLICT", "Reload settings before retrying");
    }
    @ExceptionHandler({java.io.IOException.class, java.security.GeneralSecurityException.class})
    ResponseEntity<ErrorResponse> exportUnavailable(Exception exception) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, "UNAVAILABLE", "Export could not be prepared");
    }
    @ExceptionHandler(AuthenticationServiceException.class)
    ResponseEntity<ErrorResponse> authenticationUnavailable(Exception exception) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, "UNAVAILABLE", "Authentication storage unavailable");
    }
    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<ErrorResponse> unauthorized(Exception exception) {
        return error(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Invalid credentials or session");
    }
    @ExceptionHandler({DataAccessException.class, org.springframework.transaction.TransactionException.class})
    ResponseEntity<ErrorResponse> unavailable(Exception exception) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, "UNAVAILABLE", "Storage unavailable");
    }
    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    ResponseEntity<ErrorResponse> missing(Exception exception) {
        return error(HttpStatus.NOT_FOUND, "NOT_FOUND", "Endpoint not found");
    }
    private ResponseEntity<ErrorResponse> error(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore())
                .body(ApiErrors.body(code, message));
    }
}
