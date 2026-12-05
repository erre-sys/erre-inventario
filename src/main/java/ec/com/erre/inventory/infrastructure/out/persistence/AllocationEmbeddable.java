package ec.com.erre.inventory.infrastructure.out.persistence;

import ec.com.erre.inventory.domain.SupplierPayment.Allocation;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Row of supplier_payment_allocation: what a payment paid of a purchase. */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
class AllocationEmbeddable {

    @Column(nullable = false)
    private int line;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "purchase_id", nullable = false)
    private PurchaseEntity purchase;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    static AllocationEmbeddable from(int line, Allocation allocation, PurchaseEntity purchase) {
        var row = new AllocationEmbeddable();
        row.setLine(line);
        row.setPurchase(purchase);
        row.setAmount(allocation.amount());
        return row;
    }

    Allocation toDomain() {
        return new Allocation(
                purchase.getId(), purchase.getNumber(), purchase.getInvoiceNumber(), amount);
    }
}
