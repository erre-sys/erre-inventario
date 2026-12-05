package ec.com.erre.inventory.infrastructure.out.persistence;

import ec.com.erre.inventory.domain.Audit;
import ec.com.erre.inventory.domain.Purchase.SupplierRef;
import ec.com.erre.inventory.domain.Purchase.VoidStamp;
import ec.com.erre.inventory.domain.SupplierPayment;
import ec.com.erre.inventory.domain.SupplierPayment.Method;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/** Row of supplier_payment with what it paid of each purchase. */
@Entity
@Table(name = "supplier_payment")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
class SupplierPaymentEntity {

    @Id private UUID id;

    @Column(nullable = false, updatable = false)
    private long number;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false, updatable = false)
    private SupplierEntity supplier;

    @Column(name = "payment_date", nullable = false, updatable = false)
    private LocalDate date;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10, updatable = false)
    private Method method;

    @Column(length = 60, updatable = false)
    private String reference;

    @Column(length = 500, updatable = false)
    private String notes;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(
            name = "supplier_payment_allocation",
            joinColumns = @JoinColumn(name = "payment_id"))
    @OrderBy("line")
    @BatchSize(size = 50)
    private List<AllocationEmbeddable> allocations = new ArrayList<>();

    @Column(name = "voided_by", length = 100)
    private String voidedBy;

    @Column(name = "voided_at")
    private Instant voidedAt;

    @Column(name = "void_reason", length = 200)
    private String voidReason;

    @CreatedBy
    @Column(name = "created_by", nullable = false, length = 100, updatable = false)
    private String createdBy;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    SupplierPayment toDomain() {
        return new SupplierPayment(
                id,
                number,
                new SupplierRef(supplier.getId(), supplier.getLegalName()),
                date,
                method,
                reference,
                notes,
                allocations.stream().map(AllocationEmbeddable::toDomain).toList(),
                voidedBy == null ? null : new VoidStamp(voidedBy, voidedAt, voidReason),
                new Audit(createdBy, createdAt, null, null));
    }
}
