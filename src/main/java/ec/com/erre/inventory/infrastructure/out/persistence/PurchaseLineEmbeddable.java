package ec.com.erre.inventory.infrastructure.out.persistence;

import ec.com.erre.inventory.domain.ItemRef;
import ec.com.erre.inventory.domain.LotInfo;
import ec.com.erre.inventory.domain.PurchaseLine;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Row of purchase_line. The stock unit is the one of the item, which never changes. */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
class PurchaseLineEmbeddable {

    @Column(nullable = false)
    private int line;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false)
    private ItemEntity item;

    @Column(nullable = false, length = 20)
    private String unit;

    @Column(nullable = false, precision = 15, scale = 3)
    private BigDecimal quantity;

    @Column(name = "bonus_quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal bonusQuantity;

    @Column(name = "unit_price", nullable = false, precision = 14, scale = 4)
    private BigDecimal unitPrice;

    @Column(name = "vat_rate", nullable = false, precision = 4, scale = 2)
    private BigDecimal vatRate;

    @Column(name = "stock_quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal stockQuantity;

    @Column(name = "lot_code", length = 40)
    private String lotCode;

    @Column(name = "expiry_date")
    private LocalDate expiryDate;

    static PurchaseLineEmbeddable from(PurchaseLine line, ItemEntity item) {
        var row = new PurchaseLineEmbeddable();
        row.setLine(line.line());
        row.setItem(item);
        row.setUnit(line.unit());
        row.setQuantity(line.quantity());
        row.setBonusQuantity(line.bonusQuantity());
        row.setUnitPrice(line.unitPrice());
        row.setVatRate(line.vatRate());
        row.setStockQuantity(line.stockQuantity());
        row.setLotCode(line.lot() == null ? null : line.lot().code());
        row.setExpiryDate(line.lot() == null ? null : line.lot().expiryDate());
        return row;
    }

    PurchaseLine toDomain() {
        return new PurchaseLine(
                line,
                new ItemRef(item.getId(), item.getName()),
                unit,
                quantity,
                bonusQuantity,
                unitPrice,
                vatRate,
                item.getStockUnit().getCode(),
                stockQuantity,
                expiryDate == null ? null : new LotInfo(lotCode, expiryDate));
    }
}
