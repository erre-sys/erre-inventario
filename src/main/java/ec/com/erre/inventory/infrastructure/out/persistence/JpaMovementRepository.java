package ec.com.erre.inventory.infrastructure.out.persistence;

import ec.com.erre.inventory.domain.Movement;
import ec.com.erre.inventory.domain.port.MovementRepository;
import ec.com.erre.inventory.domain.port.ResultPage;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adapter: the kardex with JPA. Days are read in the time zone of the business ({@code
 * erre.time-zone}), so "today" ends at midnight in Quito and not in UTC.
 */
@Repository
@Transactional(readOnly = true)
class JpaMovementRepository implements MovementRepository {

    private final MovementJpaRepository movements;
    private final ItemJpaRepository items;
    private final ZoneId zone;

    JpaMovementRepository(
            MovementJpaRepository movements,
            ItemJpaRepository items,
            @Value("${erre.time-zone:America/Guayaquil}") String zone) {
        this.movements = movements;
        this.items = items;
        this.zone = ZoneId.of(zone);
    }

    /** Must run inside the transaction that moved the stock. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Movement add(Movement movement) {
        var item = items.getReferenceById(movement.item().id());
        return movements.saveAndFlush(MovementEntity.from(movement, item)).toDomain();
    }

    @Override
    public ResultPage<Movement> findByItem(
            UUID itemId, LocalDate from, LocalDate to, int page, int size) {
        Specification<MovementEntity> spec =
                (root, query, cb) -> {
                    var predicates = new ArrayList<Predicate>();
                    predicates.add(cb.equal(root.get("item").get("id"), itemId));
                    if (from != null) {
                        predicates.add(
                                cb.greaterThanOrEqualTo(
                                        root.<Instant>get("createdAt"), startOf(from)));
                    }
                    if (to != null) {
                        predicates.add(
                                cb.lessThan(
                                        root.<Instant>get("createdAt"), startOf(to.plusDays(1))));
                    }
                    return cb.and(predicates.toArray(Predicate[]::new));
                };
        var sort = Sort.by(Sort.Direction.DESC, "createdAt", "seq");
        var result = movements.findAll(spec, PageRequest.of(page, size, sort));
        return new ResultPage<>(
                result.getContent().stream().map(MovementEntity::toDomain).toList(),
                page,
                size,
                result.getTotalElements());
    }

    private Instant startOf(LocalDate day) {
        return day.atStartOfDay(zone).toInstant();
    }
}
