package ru.nodewatch.dto;

import jakarta.validation.constraints.*;

public record LoginRequest(@NotBlank @Size(max = 128) String login, @NotEmpty String password) {
    @Override
    public String toString() { return "LoginRequest[credentials=<redacted>]"; }
}
