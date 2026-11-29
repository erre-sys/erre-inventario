package ec.com.erre.inventory.infrastructure.out.persistence;

import ec.com.erre.inventory.domain.port.SupplierSearch;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

/** Translates a supplier search into JPA criteria. Only the filters present are applied. */
final class SupplierSpecifications {

    private static final char ESCAPE = '\\';

    private SupplierSpecifications() {}

    static Specification<SupplierEntity> matching(SupplierSearch search) {
        return (root, query, cb) -> {
            var predicates = new ArrayList<Predicate>();
            if (search.active() != null) {
                predicates.add(cb.equal(root.get("active"), search.active()));
            }
            if (search.text() != null) {
                var pattern =
                        "%"
                                + UnitSpecifications.escapeLike(
                                        search.text().toLowerCase(Locale.ROOT))
                                + "%";
                predicates.add(
                        cb.or(
                                cb.like(cb.lower(root.get("legalName")), pattern, ESCAPE),
                                cb.like(cb.lower(root.get("tradeName")), pattern, ESCAPE),
                                cb.like(
                                        cb.lower(root.get("identificationNumber")),
                                        pattern,
                                        ESCAPE)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
