package ec.com.erre.inventory.infrastructure.out.persistence;

import ec.com.erre.inventory.domain.ItemRef;
import ec.com.erre.inventory.domain.Movement;
import ec.com.erre.inventory.domain.Movement.DocumentRef;
import ec.com.erre.inventory.domain.Movement.DocumentType;
import ec.com.erre.inventory.domain.MovementType;
import ec.com.erre.inventory.domain.MovementType.Direction;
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
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/** Row of the kardex. Written once: no column is updatable. */
@Entity
@Table(name = "stock_movement")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
class MovementEntity {

    @Id private UUID id;

    /** Database order of the movements of the same instant. */
    @Column(insertable = false, updatable = false)
    private Long seq;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false, updatable = false)
    private ItemEntity item;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private MovementType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 3, updatable = false)
    private Direction direction;

    @Column(nullable = false, precision = 15, scale = 3, updatable = false)
    private BigDecimal quantity;

    @Column(name = "unit_cost", nullable = false, precision = 18, scale = 6, updatable = false)
    private BigDecimal unitCost;

    @Column(
            name = "unit_cost_with_vat",
            nullable = false,
            precision = 18,
            scale = 6,
            updatable = false)
    private BigDecimal unitCostWithVat;

    @Column(nullable = false, precision = 15, scale = 3, updatable = false)
    private BigDecimal balance;

    @Column(name = "average_cost", nullable = false, precision = 18, scale = 6, updatable = false)
    private BigDecimal averageCost;

    @Column(
            name = "average_cost_with_vat",
            nullable = false,
            precision = 18,
            scale = 6,
            updatable = false)
    private BigDecimal averageCostWithVat;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", length = 10, updatable = false)
    private DocumentType documentType;

    @Column(name = "document_id", updatable = false)
    private UUID documentId;

    @Column(name = "document_number", updatable = false)
    private Long documentNumber;

    @Column(length = 200, updatable = false)
    private String note;

    @CreatedBy
    @Column(name = "created_by", nullable = false, length = 100, updatable = false)
    private String createdBy;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    static MovementEntity from(Movement movement, ItemEntity item) {
        var entity = new MovementEntity();
        entity.setId(movement.id());
        entity.setItem(item);
        entity.setType(movement.type());
        entity.setDirection(movement.direction());
        entity.setQuantity(movement.quantity());
        entity.setUnitCost(movement.unitCost());
        entity.setUnitCostWithVat(movement.unitCostWithVat());
        entity.setBalance(movement.balance());
        entity.setAverageCost(movement.averageCost());
        entity.setAverageCostWithVat(movement.averageCostWithVat());
        var document = movement.document();
        if (document != null) {
            entity.setDocumentType(document.type());
            entity.setDocumentId(document.id());
            entity.setDocumentNumber(document.number());
        }
        entity.setNote(movement.note());
        return entity;
    }

    Movement toDomain() {
        return new Movement(
                id,
                new ItemRef(item.getId(), item.getName()),
                type,
                direction,
                quantity,
                unitCost,
                unitCostWithVat,
                balance,
                averageCost,
                averageCostWithVat,
                documentType == null
                        ? null
                        : new DocumentRef(documentType, documentId, documentNumber),
                note,
                createdAt,
                createdBy);
    }
}
