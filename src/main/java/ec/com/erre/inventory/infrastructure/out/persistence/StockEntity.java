package ec.com.erre.inventory.infrastructure.out.persistence;

import ec.com.erre.inventory.domain.Stock;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Row of item_stock: one per item, created with the item. */
@Entity
@Table(name = "item_stock")
@Getter
@Setter
@NoArgsConstructor
class StockEntity {

    @Id private UUID itemId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id")
    private ItemEntity item;

    @Column(nullable = false, precision = 15, scale = 3)
    private BigDecimal quantity;

    @Column(name = "average_cost", nullable = false, precision = 18, scale = 6)
    private BigDecimal averageCost;

    @Column(name = "average_cost_with_vat", nullable = false, precision = 18, scale = 6)
    private BigDecimal averageCostWithVat;

    @Column(name = "last_cost", precision = 18, scale = 6)
    private BigDecimal lastCost;

    @Column(name = "last_cost_with_vat", precision = 18, scale = 6)
    private BigDecimal lastCostWithVat;

    /** The empty stock of a new item. */
    static StockEntity of(ItemEntity item) {
        var entity = new StockEntity();
        entity.setItem(item);
        entity.update(Stock.empty(item.getId()));
        return entity;
    }

    void update(Stock stock) {
        setQuantity(stock.quantity());
        setAverageCost(stock.averageCost());
        setAverageCostWithVat(stock.averageCostWithVat());
        setLastCost(stock.lastCost());
        setLastCostWithVat(stock.lastCostWithVat());
    }

    Stock toDomain() {
        return new Stock(
                itemId, quantity, averageCost, averageCostWithVat, lastCost, lastCostWithVat);
    }
}
