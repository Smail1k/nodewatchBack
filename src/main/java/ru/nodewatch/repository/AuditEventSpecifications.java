package ru.nodewatch.repository;

import jakarta.persistence.criteria.*;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;
import ru.nodewatch.dto.EventQuery;
import ru.nodewatch.entity.StoredAuditEvent;

/** JSONB-фильтры остаются в слое доступа к данным; значения передаются как параметры. */
public final class AuditEventSpecifications {
    private AuditEventSpecifications() { }

    public static Specification<StoredAuditEvent> matching(EventQuery filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.greaterThanOrEqualTo(root.get("occurredAt"), filter.from()));
            predicates.add(cb.lessThan(root.get("occurredAt"), filter.to()));
            if (filter.category() != null) {
                predicates.add(cb.equal(field(root, cb, "category"), filter.category().name()));
            }
            if (filter.outcome() != null) {
                predicates.add(cb.equal(field(root, cb, "outcome"), filter.outcome().name()));
            }
            if (filter.actor() != null) {
                predicates.add(contains(root, cb, "actor", filter.actor()));
            }
            if (filter.object() != null) {
                predicates.add(contains(root, cb, "object", filter.object()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static Expression<String> field(Root<StoredAuditEvent> root, CriteriaBuilder cb, String name) {
        return cb.function("jsonb_extract_path_text", String.class, root.get("payload"), cb.literal(name));
    }

    private static Predicate contains(Root<StoredAuditEvent> root, CriteriaBuilder cb,
            String name, String value) {
        return cb.greaterThan(cb.locate(cb.lower(field(root, cb, name)),
                cb.lower(cb.literal(value))), 0);
    }
}
