package ru.nodewatch.dto;

import java.time.Instant;

public record SessionResponse(String accessToken, String tokenType, Instant expiresAt, Instant serverTime) {
    @Override
    public String toString() { return "SessionResponse[accessToken=<redacted>]"; }
}
