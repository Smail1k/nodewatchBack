package ru.nodewatch.entity;

import java.time.Instant;
import jakarta.persistence.*;
import com.fasterxml.jackson.databind.JsonNode;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "failed_login_state")
public class StoredFailedLoginState {
    @EmbeddedId private FailedLoginStateId id;
    private Instant processedAt;
    private Instant raisedAt;
    private Integer windowSeconds;
    private Integer attemptCount;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb") private JsonNode attempts;
    protected StoredFailedLoginState() { }
    public StoredFailedLoginState(FailedLoginStateId id) {
        this.id = id;
        this.attempts = com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.arrayNode();
    }
    public Instant getProcessedAt() { return processedAt; }
    public Instant getRaisedAt() { return raisedAt; }
    public JsonNode getAttempts() { return attempts; }
    public boolean sameParameters(int count, int seconds) {
        return Integer.valueOf(count).equals(attemptCount) && Integer.valueOf(seconds).equals(windowSeconds);
    }
    public void store(Instant processed, Instant raised, JsonNode values, int count, int seconds) {
        processedAt = processed; raisedAt = raised; attempts = values;
        attemptCount = count; windowSeconds = seconds;
    }
}
