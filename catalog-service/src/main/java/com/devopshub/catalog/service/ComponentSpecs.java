package com.devopshub.catalog.service;

import com.devopshub.catalog.entity.Component;
import com.devopshub.catalog.entity.ComponentKind;
import com.devopshub.catalog.entity.ComponentStatus;
import com.devopshub.catalog.entity.Lifecycle;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Search/filter criteria for the component list. */
public record ComponentSpecs(String q, ComponentKind kind, Lifecycle lifecycle, ComponentStatus status,
                             Long ownerTeamId, Long systemId, String tag, boolean includeArchived) {

    public Specification<Component> toSpecification() {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (q != null && !q.isBlank()) {
                String like = "%" + escape(q.trim().toLowerCase(Locale.ROOT)) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), like, '\\'),
                        cb.like(cb.lower(root.get("slug")), like, '\\'),
                        cb.like(cb.lower(root.get("description")), like, '\\')));
            }
            if (kind != null) {
                predicates.add(cb.equal(root.get("kind"), kind));
            }
            if (lifecycle != null) {
                predicates.add(cb.equal(root.get("lifecycle"), lifecycle));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            } else if (!includeArchived) {
                predicates.add(cb.notEqual(root.get("status"), ComponentStatus.ARCHIVED));
            }
            if (ownerTeamId != null) {
                predicates.add(cb.equal(root.get("ownerTeamId"), ownerTeamId));
            }
            if (systemId != null) {
                predicates.add(cb.equal(root.get("system").get("id"), systemId));
            }
            if (tag != null && !tag.isBlank()) {
                query.distinct(true);
                predicates.add(cb.equal(root.join("tags"), tag.trim().toLowerCase(Locale.ROOT)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
