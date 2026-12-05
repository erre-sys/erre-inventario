package ec.com.erre.inventory.infrastructure.out.persistence;

import ec.com.erre.inventory.domain.Audit;
import ec.com.erre.inventory.domain.Purchase;
import ec.com.erre.inventory.domain.Purchase.Stamp;
import ec.com.erre.inventory.domain.Purchase.SupplierRef;
import ec.com.erre.inventory.domain.Purchase.VoidStamp;
import ec.com.erre.inventory.domain.PurchaseStatus;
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
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/** Row of purchase with its lines. The lines of a page are loaded in batches, not one by one. */
@Entity
@Table(name = "purchase")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
class PurchaseEntity {

    @Id private UUID id;

    @Column(nullable = false, updatable = false)
    private long number;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false)
    private SupplierEntity supplier;

    @Column(name = "purchase_date", nullable = false)
    private LocalDate date;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Column(name = "invoice_number", length = 40)
    private String invoiceNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private PurchaseStatus status;

    @Column(length = 500)
    private String notes;

    /** Kept with every save, so lists can filter by what is still owed. */
    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal total;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal paid;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "purchase_line", joinColumns = @JoinColumn(name = "purchase_id"))
    @OrderBy("line")
    @BatchSize(size = 50)
    private List<PurchaseLineEmbeddable> lines = new ArrayList<>();

    @Column(name = "confirmed_by", length = 100)
    private String confirmedBy;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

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

    @LastModifiedBy
    @Column(name = "updated_by", length = 100)
    private String updatedBy;

    @LastModifiedDate
    @Column(name = "updated_at")
    private Instant updatedAt;

    /**
     * Copies everything but the id, the number and the audit. The lines are replaced (only a draft
     * changes its lines).
     */
    void update(Purchase purchase, SupplierEntity newSupplier, Function<UUID, ItemEntity> items) {
        setSupplier(newSupplier);
        setDate(purchase.date());
        setDueDate(purchase.dueDate());
        setInvoiceNumber(purchase.invoiceNumber());
        setStatus(purchase.status());
        setNotes(purchase.notes());
        setTotal(purchase.total());
        setPaid(purchase.paid());
        lines.clear();
        purchase.lines()
                .forEach(line ->
                        lines.add(
                                PurchaseLineEmbeddable.from(line, items.apply(line.item().id()))));
        var confirmed = purchase.confirmed();
        setConfirmedBy(confirmed == null ? null : confirmed.by());
        setConfirmedAt(confirmed == null ? null : confirmed.at());
        var voided = purchase.voided();
        setVoidedBy(voided == null ? null : voided.by());
        setVoidedAt(voided == null ? null : voided.at());
        setVoidReason(voided == null ? null : voided.reason());
    }

    Purchase toDomain() {
        return new Purchase(
                id,
                number,
                new SupplierRef(supplier.getId(), supplier.getLegalName()),
                date,
                dueDate,
                invoiceNumber,
                status,
                notes,
                lines.stream().map(PurchaseLineEmbeddable::toDomain).toList(),
                paid,
                confirmedBy == null ? null : new Stamp(confirmedBy, confirmedAt),
                voidedBy == null ? null : new VoidStamp(voidedBy, voidedAt, voidReason),
                new Audit(createdBy, createdAt, updatedBy, updatedAt));
    }
}
