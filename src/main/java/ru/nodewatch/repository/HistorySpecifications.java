package ru.nodewatch.repository;

import java.time.Instant;
import java.util.ArrayList;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import ru.nodewatch.dto.AlertQuery;
import ru.nodewatch.entity.*;

public final class HistorySpecifications {
    private HistorySpecifications() { }

    public static Specification<ObservedMetrics> metrics(Instant from, Instant to) {
        return (root, query, cb) -> cb.and(cb.greaterThanOrEqualTo(root.get("measuredAt"), from),
                cb.lessThan(root.get("measuredAt"), to));
    }

    public static Specification<StoredAlert> alerts(AlertQuery filter) {
        return (root, query, cb) -> {
            var predicates = new ArrayList<Predicate>();
            predicates.add(cb.greaterThanOrEqualTo(root.get("raisedAt"), filter.from()));
            predicates.add(cb.lessThan(root.get("raisedAt"), filter.to()));
            if (filter.state() != null) predicates.add(cb.equal(root.get("state"), filter.state()));
            if (filter.severity() != null) predicates.add(cb.equal(cb.function("jsonb_extract_path_text",
                    String.class, root.get("payload"), cb.literal("severity")), filter.severity()));
            if (filter.ruleId() != null) predicates.add(cb.equal(cb.function("jsonb_extract_path_text",
                    String.class, root.get("payload"), cb.literal("ruleId")), filter.ruleId().toString()));
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
