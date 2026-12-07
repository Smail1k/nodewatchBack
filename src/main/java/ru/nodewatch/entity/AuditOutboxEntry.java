package ru.nodewatch.entity;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.*;

@Entity
@Table(name = "audit_outbox")
public class AuditOutboxEntry {
    @Id private UUID id;
    @Column(name = "delivery_order", insertable = false, updatable = false) private long deliveryOrder;
    @Column(nullable = false, columnDefinition = "text") private String envelope;
    @Column(nullable = false) private Instant createdAt;
    protected AuditOutboxEntry() { }
    public AuditOutboxEntry(UUID id, String envelope, Instant createdAt) {
        this.id = id; this.envelope = envelope; this.createdAt = createdAt;
    }
    public UUID getId() { return id; }
    public String getEnvelope() { return envelope; }
}
