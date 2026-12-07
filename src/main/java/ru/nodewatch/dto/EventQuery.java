package ru.nodewatch.dto;

import java.time.Instant;
import jakarta.validation.constraints.*;
import org.springframework.format.annotation.DateTimeFormat;

public record EventQuery(
        @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
        @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
        AuditEventMessage.Category category, String actor, String object,
        AuditEventMessage.Outcome outcome,
        @Min(0) Integer page, @Min(1) @Max(200) Integer size,
        @Pattern(regexp = "asc|desc") String order) {
    public EventQuery {
        page = page == null ? 0 : page;
        size = size == null ? 50 : size;
        order = order == null ? "desc" : order;
    }

    @AssertTrue(message = "from must precede to")
    public boolean isValidPeriod() {
        return from == null || to == null || from.isBefore(to);
    }
}
