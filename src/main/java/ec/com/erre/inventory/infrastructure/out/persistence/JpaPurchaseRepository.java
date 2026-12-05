package ec.com.erre.inventory.infrastructure.out.persistence;

import ec.com.erre.inventory.domain.Purchase;
import ec.com.erre.inventory.domain.Purchase.SupplierRef;
import ec.com.erre.inventory.domain.PurchaseStatus;
import ec.com.erre.inventory.domain.port.Payable;
import ec.com.erre.inventory.domain.port.PurchaseRepository;
import ec.com.erre.inventory.domain.port.PurchaseSearch;
import ec.com.erre.inventory.domain.port.ResultPage;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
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
                    if (search.payable() != null || Boolean.TRUE.equals(search.overdue())) {
                        predicates.add(cb.equal(root.get("status"), PurchaseStatus.CONFIRMED));
                    }
                    if (Boolean.TRUE.equals(search.payable())
                            || Boolean.TRUE.equals(search.overdue())) {
                        predicates.add(
                                cb.lessThan(root.<BigDecimal>get("paid"), root.get("total")));
                    } else if (Boolean.FALSE.equals(search.payable())) {
                        predicates.add(cb.equal(root.get("paid"), root.get("total")));
                    }
                    if (search.dueBy() != null) {
                        predicates.add(
                                cb.lessThanOrEqualTo(
                                        root.<LocalDate>get("dueDate"), search.dueBy()));
                    }
                    if (Boolean.TRUE.equals(search.overdue())) {
                        predicates.add(cb.lessThan(root.<LocalDate>get("dueDate"), search.today()));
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

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Purchase> lock(UUID id) {
        return purchases.findForUpdate(id).map(PurchaseEntity::toDomain);
    }

    @Override
    public List<Payable> payables(LocalDate today) {
        return purchases.payables(today).stream()
                .map(row ->
                        new Payable(
                                new SupplierRef((UUID) row[0], (String) row[1]),
                                ((Number) row[2]).intValue(),
                                (BigDecimal) row[3],
                                (BigDecimal) row[4],
                                (LocalDate) row[5]))
                .toList();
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
