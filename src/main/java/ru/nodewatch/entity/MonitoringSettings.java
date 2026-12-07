package ru.nodewatch.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "monitoring_settings")
public class MonitoringSettings {
    @Id @Column(name = "singleton_id") private Short id;
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb") private com.fasterxml.jackson.databind.JsonNode configuration;
    @Version @Column(nullable = false) private Long revision;
    @Column(name = "updated_at", nullable = false) private java.time.Instant updatedAt;
    public Long getRevision() { return revision; }
    public void replaceConfiguration(com.fasterxml.jackson.databind.JsonNode value, java.time.Instant now) {
        configuration = value;
        updatedAt = now;
    }
    public com.fasterxml.jackson.databind.JsonNode getConfiguration() { return configuration; }
    protected MonitoringSettings() { }
}
