package ru.nodewatch.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "administrator")
public class Administrator {
    @Id
    @Column(name = "singleton_id")
    private Short id;
    @Column(nullable = false, length = 128)
    private String login;
    @Column(name = "password_hash", nullable = false, columnDefinition = "text")
    private String passwordHash;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Administrator() { }

    public Administrator(String login, String passwordHash, Instant createdAt) {
        this.id = 1;
        this.login = login;
        this.passwordHash = passwordHash;
        this.createdAt = createdAt;
    }

    public String getLogin() { return login; }
    public String getPasswordHash() { return passwordHash; }
}
