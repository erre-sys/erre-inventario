package ec.com.erre.inventory.infrastructure.out.persistence;

import ec.com.erre.inventory.domain.Purchase;
import ec.com.erre.inventory.domain.port.PurchaseRepository;
import ec.com.erre.inventory.domain.port.PurchaseSearch;
import ec.com.erre.inventory.domain.port.ResultPage;
import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adapter: purchases with JPA. A new purchase takes the next consecutive number. */
@Repository
@Transactional(readOnly = true)
class JpaPurchaseRepository implements PurchaseRepository {

    private final PurchaseJpaRepository purchases;
    private final SupplierJpaRepository suppliers;
    private final ItemJpaRepository items;

    JpaPurchaseRepository(
            PurchaseJpaRepository purchases,
            SupplierJpaRepository suppliers,
            ItemJpaRepository items) {
        this.purchases = purchases;
        this.suppliers = suppliers;
        this.items = items;
    }

    @Override
    public ResultPage<Purchase> search(PurchaseSearch search) {
        Specification<PurchaseEntity> spec =
                (root, query, cb) -> {
                    var predicates = new ArrayList<Predicate>();
                    if (search.status() != null) {
                        predicates.add(cb.equal(root.get("status"), search.status()));
                    }
                    if (search.supplierId() != null) {
                        predicates.add(
                                cb.equal(root.get("supplier").get("id"), search.supplierId()));
                    }
                    if (search.from() != null) {
                        predicates.add(
                                cb.greaterThanOrEqualTo(
                                        root.<LocalDate>get("date"), search.from()));
                    }
                    if (search.to() != null) {
                        predicates.add(
                                cb.lessThanOrEqualTo(root.<LocalDate>get("date"), search.to()));
                    }
                    return cb.and(predicates.toArray(Predicate[]::new));
                };
        var sort = Sort.by(Sort.Direction.DESC, "date", "number");
        var page = purchases.findAll(spec, PageRequest.of(search.page(), search.size(), sort));
        return new ResultPage<>(
                page.getContent().stream().map(PurchaseEntity::toDomain).toList(),
                search.page(),
                search.size(),
                page.getTotalElements());
    }

    @Override
    public Optional<Purchase> findById(UUID id) {
        return purchases.findById(id).map(PurchaseEntity::toDomain);
    }

    /** Flushes so the number and the audit are in the returned purchase. */
    @Override
    @Transactional
    public Purchase save(Purchase purchase) {
        var supplier = suppliers.getReferenceById(purchase.supplier().id());
        var entity =
                purchases
                        .findById(purchase.id())
                        .orElseGet(() -> {
                            var created = new PurchaseEntity();
                            created.setId(purchase.id());
                            created.setNumber(purchases.nextNumber());
                            return created;
                        });
        entity.update(purchase, supplier, items::getReferenceById);
        return purchases.saveAndFlush(entity).toDomain();
    }
}
