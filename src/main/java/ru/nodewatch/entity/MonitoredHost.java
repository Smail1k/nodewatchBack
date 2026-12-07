package ru.nodewatch.entity;

import java.time.Instant;
import jakarta.persistence.*;

@Entity
@Table(name = "monitored_host")
public class MonitoredHost {
    @Id private Short id;
    @Column(nullable = false) private String hostname;
    @Column(name = "observed_at", nullable = false) private Instant observedAt;
    protected MonitoredHost() { }
    public MonitoredHost(String hostname, Instant observedAt) { id = 1; this.hostname = hostname; this.observedAt = observedAt; }
    public String getHostname() { return hostname; }
}
