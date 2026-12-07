package ru.nodewatch.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "alert")
public class StoredAlert {
    @Id private java.util.UUID id;
    @Column(nullable = false) private String state;
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb") private com.fasterxml.jackson.databind.JsonNode payload;
    @Column(name = "raised_at", nullable = false) private java.time.Instant raisedAt;
    @Column(name = "recovered_at") private java.time.Instant recoveredAt;
    public com.fasterxml.jackson.databind.JsonNode getPayload() { return payload; }
    @Column(name = "rule_id") private java.util.UUID ruleId;
    @Column(name = "object_id") private String objectId;
    private String kind;
    @Column(name = "source_event_id") private java.util.UUID sourceEventId;
    public StoredAlert(java.util.UUID id, java.util.UUID ruleId, String objectId,
            java.time.Instant raisedAt, com.fasterxml.jackson.databind.JsonNode payload) {
        this.id = id; this.ruleId = ruleId; this.objectId = objectId; this.raisedAt = raisedAt;
        this.kind = "THRESHOLD"; this.state = "ACTIVE"; this.payload = payload;
    }
    public static StoredAlert event(java.util.UUID id, java.util.UUID ruleId, String objectId,
            java.time.Instant raisedAt, com.fasterxml.jackson.databind.JsonNode payload) {
        var alert = new StoredAlert(id, ruleId, objectId, raisedAt, payload);
        alert.kind = "EVENT"; alert.state = "EVENT";
        if (payload.hasNonNull("sourceEventId")) {
            alert.sourceEventId = java.util.UUID.fromString(payload.path("sourceEventId").asText());
        }
        return alert;
    }
    public void recover(java.time.Instant time, com.fasterxml.jackson.databind.JsonNode value) {
        state = "RECOVERED"; recoveredAt = time; payload = value;
    }
    protected StoredAlert() { }
}
