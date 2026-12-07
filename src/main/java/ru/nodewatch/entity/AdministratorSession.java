package ru.nodewatch.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Objects;
import ru.nodewatch.service.SessionService;

/** Версия null обозначает новую сессию с заранее заданным хешем-идентификатором. */
@Entity
@Table(name = "administrator_session")
public class AdministratorSession {
    @Id
    @Column(name = "token_hash", length = 64, nullable = false, updatable = false)
    private String tokenHash;

    @Version
    private Long version;

    @Column(name = "issued_at", nullable = false, updatable = false)
    private Instant issuedAt;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    protected AdministratorSession() {
        // Конструктор требуется JPA; прикладной код использует проверяющий конструктор.
    }

    public AdministratorSession(String tokenHash, Instant issuedAt, Instant expiresAt) {
        this.tokenHash = Objects.requireNonNull(tokenHash);
        this.issuedAt = Objects.requireNonNull(issuedAt);
        this.expiresAt = Objects.requireNonNull(expiresAt);
        if (!tokenHash.matches("[0-9a-f]{64}")
                || !expiresAt.equals(issuedAt.plus(SessionService.LIFETIME))) {
            throw new IllegalArgumentException("Invalid session record");
        }
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public Long getVersion() {
        return version;
    }

    public Instant getIssuedAt() {
        return issuedAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public boolean activeAt(Instant now) {
        return revokedAt == null && !now.isBefore(issuedAt) && now.isBefore(expiresAt);
    }
}
