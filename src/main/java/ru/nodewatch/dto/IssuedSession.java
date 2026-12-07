package ru.nodewatch.dto;

import java.time.Instant;

public record IssuedSession(String accessToken, Instant expiresAt, Instant serverTime) {
    /** Не допускает попадания bearer-токена в обычное журналирование объекта. */
    @Override
    public String toString() {
        return "IssuedSession[accessToken=<redacted>, expiresAt=" + expiresAt + "]";
    }
}
