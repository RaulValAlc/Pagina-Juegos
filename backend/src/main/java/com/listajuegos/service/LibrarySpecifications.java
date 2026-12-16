package com.listajuegos.service;

import com.listajuegos.entity.CatalogGame;
import com.listajuegos.entity.LibraryEntry;
import jakarta.persistence.criteria.*;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Construye la consulta de la biblioteca combinando todos los filtros activos (AND).
 * En la consulta de datos se hace fetch del catálogo y de la reseña para evitar N+1;
 * en la de conteo no (Hibernate no permite fetch en consultas de agregados).
 */
public final class LibrarySpecifications {

    private LibrarySpecifications() {
    }

    public static Specification<LibraryEntry> forUser(Long userId, LibraryFilter f) {
        return (root, query, cb) -> {
            Join<LibraryEntry, CatalogGame> catalog;
            boolean isCount = Long.class == query.getResultType() || long.class == query.getResultType();
            if (isCount) {
                catalog = root.join("catalogGame");
            } else {
                @SuppressWarnings("unchecked")
                Join<LibraryEntry, CatalogGame> fetched = (Join<LibraryEntry, CatalogGame>) (Join<?, ?>) root.fetch("catalogGame");
                catalog = fetched;
                root.fetch("review", JoinType.LEFT);
            }

            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("user").get("id"), userId));
            if (f.statuses() != null && !f.statuses().isEmpty()) {
                predicates.add(root.get("status").in(f.statuses()));
            }
            if (hasText(f.search())) {
                predicates.add(cb.like(cb.lower(catalog.get("name")), like(f.search())));
            }
            if (hasText(f.genre())) {
                predicates.add(cb.like(cb.lower(catalog.get("genres")), like(f.genre())));
            }
            if (hasText(f.platform())) {
                predicates.add(cb.equal(cb.lower(root.get("platform")), f.platform().trim().toLowerCase(Locale.ROOT)));
            }
            if (f.minRating() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("personalRating"), f.minRating()));
            }
            if (Boolean.TRUE.equals(f.reviewed())) {
                Subquery<Long> sub = query.subquery(Long.class);
                var review = sub.from(com.listajuegos.entity.Review.class);
                sub.select(review.get("id")).where(cb.equal(review.get("libraryEntry"), root));
                predicates.add(cb.exists(sub));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    /** Patrón LIKE con los comodines del usuario escapados. */
    private static String like(String value) {
        String escaped = value.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
