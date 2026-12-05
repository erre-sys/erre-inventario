package ec.com.erre.inventory.infrastructure.out.persistence;

import ec.com.erre.inventory.domain.Lot;
import ec.com.erre.inventory.domain.Movement.DocumentType;
import ec.com.erre.inventory.domain.port.LotRepository;
import ec.com.erre.inventory.domain.port.ResultPage;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Adapter: lots with JPA. */
@Repository
@Transactional(readOnly = true)
class JpaLotRepository implements LotRepository {

    private final StockLotJpaRepository lots;
    private final ItemJpaRepository items;

    JpaLotRepository(StockLotJpaRepository lots, ItemJpaRepository items) {
        this.lots = lots;
        this.items = items;
    }

    @Override
    public List<Lot> available(UUID itemId) {
        return lots.available(itemId).stream().map(StockLotEntity::toDomain).toList();
    }

    @Override
    public List<Lot> bySource(DocumentType type, UUID sourceId) {
        return lots.findBySourceTypeAndSourceId(type, sourceId).stream()
                .map(StockLotEntity::toDomain)
                .toList();
    }

    @Override
    public ResultPage<Lot> search(UUID itemId, LocalDate expiringBy, int page, int size) {
        Specification<StockLotEntity> spec =
                (root, query, cb) -> {
                    var predicates = new ArrayList<Predicate>();
                    predicates.add(
                            cb.greaterThan(root.<BigDecimal>get("quantity"), BigDecimal.ZERO));
                    if (itemId != null) {
                        predicates.add(cb.equal(root.get("item").get("id"), itemId));
                    }
                    if (expiringBy != null) {
                        predicates.add(
                                cb.lessThanOrEqualTo(
                                        root.<LocalDate>get("expiryDate"), expiringBy));
                    }
                    return cb.and(predicates.toArray(Predicate[]::new));
                };
        var sort = Sort.by("expiryDate", "receivedOn", "createdAt");
        var result = lots.findAll(spec, PageRequest.of(page, size, sort));
        return new ResultPage<>(
                result.getContent().stream().map(StockLotEntity::toDomain).toList(),
                page,
                size,
                result.getTotalElements());
    }

    /** A new lot, or what is left of one. Must run inside the transaction that moved the stock. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Lot save(Lot lot) {
        var entity = lots.findById(lot.id()).orElse(null);
        if (entity == null) {
            entity = StockLotEntity.from(lot, items.getReferenceById(lot.item().id()));
        } else {
            entity.setQuantity(lot.quantity());
        }
        return lots.saveAndFlush(entity).toDomain();
    }
}
