package ru.nodewatch.entity;

import java.time.Instant;
import jakarta.persistence.*;
import ru.nodewatch.domain.ThresholdState;

@Entity
@Table(name = "threshold_state")
public class StoredThresholdState {
    @EmbeddedId private ThresholdStateId id;
    private Instant lastProcessedAt;
    private Instant previousValidAt;
    private Instant aboveSince;
    @Column(nullable = false) private boolean active;
    private Double threshold;
    private Integer durationSeconds;
    protected StoredThresholdState() { }

    public ThresholdState state(double value, int duration) {
        boolean changed = threshold == null || Double.compare(threshold, value) != 0
                || durationSeconds == null || durationSeconds != duration;
        return new ThresholdState(lastProcessedAt, changed ? null : previousValidAt,
                changed ? null : aboveSince, active);
    }
    public void store(ThresholdState value, double threshold, int duration) {
        lastProcessedAt = value.lastProcessedAt(); previousValidAt = value.previousValidAt();
        aboveSince = value.aboveSince(); active = value.active(); this.threshold = threshold; durationSeconds = duration;
    }
}
