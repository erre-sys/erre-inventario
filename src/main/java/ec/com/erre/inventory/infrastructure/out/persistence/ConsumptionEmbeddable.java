package ec.com.erre.inventory.infrastructure.out.persistence;

import ec.com.erre.inventory.domain.ItemRef;
import ec.com.erre.inventory.domain.Production.Consumption;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Row of production_consumption. */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
class ConsumptionEmbeddable {

    @Column(nullable = false)
    private int line;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false)
    private ItemEntity item;

    @Column(nullable = false, precision = 15, scale = 3)
    private BigDecimal quantity;

    @Column(name = "unit_cost", nullable = false, precision = 18, scale = 6)
    private BigDecimal unitCost;

    @Column(name = "unit_cost_with_vat", nullable = false, precision = 18, scale = 6)
    private BigDecimal unitCostWithVat;

    static ConsumptionEmbeddable from(int line, Consumption used, ItemEntity item) {
        var row = new ConsumptionEmbeddable();
        row.setLine(line);
        row.setItem(item);
        row.setQuantity(used.quantity());
        row.setUnitCost(used.unitCost());
        row.setUnitCostWithVat(used.unitCostWithVat());
        return row;
    }

    Consumption toDomain() {
        return new Consumption(
                new ItemRef(item.getId(), item.getName()),
                quantity,
                item.getStockUnit().getCode(),
                unitCost,
                unitCostWithVat);
    }
}
