package ru.nodewatch.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "service_observation")
public class ServiceObservation {
    @Id private String name;
    @Column(name = "display_name") private String displayName;
    @Column(name = "measured_at") private java.time.Instant measuredAt;
    @Column(nullable = false) private String state;
    public String getName() { return name; }
    public String getDisplayName() { return displayName; }
    public java.time.Instant getMeasuredAt() { return measuredAt; }
    public String getState() { return state; }
    public ServiceObservation(String name, String displayName, java.time.Instant time, String state) {
        this.name = name; this.displayName = displayName; measuredAt = time; this.state = state;
    }
    protected ServiceObservation() { }
}
