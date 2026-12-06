package ec.com.erre.inventory.infrastructure.out.persistence;

import ec.com.erre.inventory.domain.Audit;
import ec.com.erre.inventory.domain.ItemRef;
import ec.com.erre.inventory.domain.Production;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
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

/** Row of production with its consumptions. Written once. */
@Entity
@Table(name = "production")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
class ProductionEntity {

    @Id private UUID id;

    @Column(nullable = false, updatable = false)
    private long number;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false, updatable = false)
    private ItemEntity item;

    @Column(nullable = false, precision = 15, scale = 3, updatable = false)
    private BigDecimal quantity;

    @Column(length = 200, updatable = false)
    private String note;

    /** What a portion of the preparation weighed when it was produced. */
    @Column(name = "portion_size", precision = 15, scale = 3, updatable = false)
    private BigDecimal portionSize;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(
            name = "production_consumption",
            joinColumns = @JoinColumn(name = "production_id"))
    @OrderBy("line")
    @BatchSize(size = 50)
    private List<ConsumptionEmbeddable> consumptions = new ArrayList<>();

    @CreatedBy
    @Column(name = "created_by", nullable = false, length = 100, updatable = false)
    private String createdBy;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    Production toDomain() {
        return new Production(
                id,
                number,
                new ItemRef(item.getId(), item.getName()),
                quantity,
                item.getStockUnit().getCode(),
                note,
                consumptions.stream().map(ConsumptionEmbeddable::toDomain).toList(),
                portionSize,
                new Audit(createdBy, createdAt, null, null));
    }
}
