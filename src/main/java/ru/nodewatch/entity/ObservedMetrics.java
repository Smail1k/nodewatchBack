package ru.nodewatch.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "metric_sample")
public class ObservedMetrics {
    @Id private java.util.UUID id;
    @Column(name = "measured_at", nullable = false) private java.time.Instant measuredAt;
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb") private com.fasterxml.jackson.databind.JsonNode payload;
    public java.time.Instant getMeasuredAt() { return measuredAt; }
    public com.fasterxml.jackson.databind.JsonNode getPayload() { return payload; }
    public ObservedMetrics(java.util.UUID id, java.time.Instant time, com.fasterxml.jackson.databind.JsonNode payload) {
        this.id = id; measuredAt = time; this.payload = payload;
    }
    protected ObservedMetrics() { }
}
