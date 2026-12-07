package ru.nodewatch.dto;

import java.time.Instant;
import jakarta.validation.constraints.*;
import org.springframework.format.annotation.DateTimeFormat;

public record PeriodQuery(
        @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
        @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
        @Min(0) Integer page, @Min(1) @Max(200) Integer size,
        @Pattern(regexp = "asc|desc") String order) {
    public PeriodQuery {
        page = page == null ? 0 : page;
        size = size == null ? 50 : size;
        order = order == null ? "desc" : order;
    }
    @AssertTrue
    public boolean isValidPeriod() { return from == null || to == null || from.isBefore(to); }
}
