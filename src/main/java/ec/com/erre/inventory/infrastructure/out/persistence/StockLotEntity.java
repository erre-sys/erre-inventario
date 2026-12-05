package ec.com.erre.inventory.infrastructure.out.persistence;

import ec.com.erre.inventory.domain.ItemRef;
import ec.com.erre.inventory.domain.Lot;
import ec.com.erre.inventory.domain.LotInfo;
import ec.com.erre.inventory.domain.Movement.DocumentRef;
import ec.com.erre.inventory.domain.Movement.DocumentType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/** Row of stock_lot. Only what is left changes. */
@Entity
@Table(name = "stock_lot")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
class StockLotEntity {

    @Id private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false, updatable = false)
    private ItemEntity item;

    @Column(length = 40, updatable = false)
    private String code;

    @Column(name = "expiry_date", nullable = false, updatable = false)
    private LocalDate expiryDate;

    @Column(name = "received_on", nullable = false, updatable = false)
    private LocalDate receivedOn;

    @Column(nullable = false, precision = 15, scale = 3, updatable = false)
    private BigDecimal received;

    @Column(nullable = false, precision = 15, scale = 3)
    private BigDecimal quantity;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 10, updatable = false)
    private DocumentType sourceType;

    @Column(name = "source_id", nullable = false, updatable = false)
    private UUID sourceId;

    @Column(name = "source_number", nullable = false, updatable = false)
    private long sourceNumber;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    static StockLotEntity from(Lot lot, ItemEntity item) {
        var entity = new StockLotEntity();
        entity.setId(lot.id());
        entity.setItem(item);
        entity.setCode(lot.info().code());
        entity.setExpiryDate(lot.info().expiryDate());
        entity.setReceivedOn(lot.receivedOn());
        entity.setReceived(lot.received());
        entity.setQuantity(lot.quantity());
        entity.setSourceType(lot.source().type());
        entity.setSourceId(lot.source().id());
        entity.setSourceNumber(lot.source().number());
        return entity;
    }

    Lot toDomain() {
        return new Lot(
                id,
                new ItemRef(item.getId(), item.getName()),
                item.getStockUnit().getCode(),
                new LotInfo(code, expiryDate),
                receivedOn,
                received,
                quantity,
                new DocumentRef(sourceType, sourceId, sourceNumber));
    }
}
