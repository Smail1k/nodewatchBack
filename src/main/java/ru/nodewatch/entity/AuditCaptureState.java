package ru.nodewatch.entity;

import jakarta.persistence.*;
import com.fasterxml.jackson.databind.JsonNode;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "audit_capture_state")
public class AuditCaptureState {
    @Id private short id;
    @Version private long revision;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb") private JsonNode checkpoints;
    protected AuditCaptureState() { }
    public JsonNode getCheckpoints() { return checkpoints; }
    public long getRevision() { return revision; }
    public void replace(JsonNode value) { checkpoints = value; }
}
