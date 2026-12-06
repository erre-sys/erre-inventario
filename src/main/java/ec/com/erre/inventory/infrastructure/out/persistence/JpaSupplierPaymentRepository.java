package ec.com.erre.inventory.infrastructure.out.persistence;

import ec.com.erre.inventory.domain.SupplierPayment;
import ec.com.erre.inventory.domain.port.ResultPage;
import ec.com.erre.inventory.domain.port.SupplierPaymentRepository;
import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Adapter: payments to suppliers with JPA. A new payment takes the next consecutive number. */
@Repository
@Transactional(readOnly = true)
class JpaSupplierPaymentRepository implements SupplierPaymentRepository {

    private final SupplierPaymentJpaRepository payments;
    private final SupplierJpaRepository suppliers;
    private final PurchaseJpaRepository purchases;

    JpaSupplierPaymentRepository(
            SupplierPaymentJpaRepository payments,
            SupplierJpaRepository suppliers,
            PurchaseJpaRepository purchases) {
        this.payments = payments;
        this.suppliers = suppliers;
        this.purchases = purchases;
    }

    @Override
    public ResultPage<SupplierPayment> search(
            UUID supplierId,
            UUID purchaseId,
            Boolean active,
            LocalDate from,
            LocalDate to,
            int page,
            int size) {
        Specification<SupplierPaymentEntity> spec =
                (root, query, cb) -> {
                    var predicates = new ArrayList<Predicate>();
                    if (supplierId != null) {
                        predicates.add(cb.equal(root.get("supplier").get("id"), supplierId));
                    }
                    if (purchaseId != null) {
                        // A purchase is paid once per payment: the join adds no duplicates
                        var allocation = root.join("allocations");
                        predicates.add(cb.equal(allocation.get("purchase").get("id"), purchaseId));
                    }
                    if (active != null) {
                        predicates.add(
                                active
                                        ? cb.isNull(root.get("voidedBy"))
                                        : cb.isNotNull(root.get("voidedBy")));
                    }
                    if (from != null) {
                        predicates.add(cb.greaterThanOrEqualTo(root.<LocalDate>get("date"), from));
                    }
                    if (to != null) {
                        predicates.add(cb.lessThanOrEqualTo(root.<LocalDate>get("date"), to));
                    }
                    return cb.and(predicates.toArray(Predicate[]::new));
                };
        var sort = Sort.by(Sort.Direction.DESC, "date", "number");
        var result = payments.findAll(spec, PageRequest.of(page, size, sort));
        return new ResultPage<>(
                result.getContent().stream().map(SupplierPaymentEntity::toDomain).toList(),
                page,
                size,
                result.getTotalElements());
    }

    @Override
    public Optional<SupplierPayment> findById(UUID id) {
        return payments.findById(id).map(SupplierPaymentEntity::toDomain);
    }

    /** Must run inside the transaction that changed what is paid of the purchases. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public SupplierPayment save(SupplierPayment payment) {
        var entity = payments.findById(payment.id()).orElse(null);
        if (entity == null) {
            entity = new SupplierPaymentEntity();
            entity.setId(payment.id());
            entity.setNumber(payments.nextNumber());
            entity.setSupplier(suppliers.getReferenceById(payment.supplier().id()));
            entity.setDate(payment.date());
            entity.setMethod(payment.method());
            entity.setReference(payment.reference());
            entity.setNotes(payment.notes());
            var line = 1;
            for (var allocation : payment.allocations()) {
                entity.getAllocations()
                        .add(
                                AllocationEmbeddable.from(
                                        line++,
                                        allocation,
                                        purchases.getReferenceById(allocation.purchaseId())));
            }
        }
        var voided = payment.voided();
        entity.setVoidedBy(voided == null ? null : voided.by());
        entity.setVoidedAt(voided == null ? null : voided.at());
        entity.setVoidReason(voided == null ? null : voided.reason());
        return payments.saveAndFlush(entity).toDomain();
    }
}
