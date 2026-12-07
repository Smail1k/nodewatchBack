package ru.nodewatch.entity;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class FailedLoginStateId implements Serializable {
    @java.io.Serial private static final long serialVersionUID = 1L;
    @Column(name = "rule_id") private UUID ruleId;
    @Column(name = "object_id") private String objectId;
    protected FailedLoginStateId() { }
    public FailedLoginStateId(UUID ruleId, String objectId) { this.ruleId = ruleId; this.objectId = objectId; }
    @Override public boolean equals(Object other) {
        return other instanceof FailedLoginStateId key
                && Objects.equals(ruleId, key.ruleId) && Objects.equals(objectId, key.objectId);
    }
    @Override public int hashCode() { return Objects.hash(ruleId, objectId); }
}
