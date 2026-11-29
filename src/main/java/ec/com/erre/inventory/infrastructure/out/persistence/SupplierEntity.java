package ec.com.erre.inventory.infrastructure.out.persistence;

import ec.com.erre.inventory.domain.Audit;
import ec.com.erre.inventory.domain.Contact;
import ec.com.erre.inventory.domain.Identification;
import ec.com.erre.inventory.domain.IdentificationType;
import ec.com.erre.inventory.domain.Supplier;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/** Row of the supplier table. The identification and the contact are stored as columns. */
@Entity
@Table(name = "supplier")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
class SupplierEntity {

    @Id private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "identification_type", nullable = false, length = 10)
    private IdentificationType identificationType;

    @Column(name = "identification_number", nullable = false, length = 20)
    private String identificationNumber;

    @Column(name = "legal_name", nullable = false, length = 120)
    private String legalName;

    @Column(name = "trade_name", length = 120)
    private String tradeName;

    @Column(name = "contact_name", length = 80)
    private String contactName;

    @Column(length = 20)
    private String phone;

    @Column(length = 120)
    private String email;

    @Column(length = 200)
    private String address;

    @Column(name = "credit_days", nullable = false)
    private int creditDays;

    @Column(length = 500)
    private String notes;

    @Column(nullable = false)
    private boolean active;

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

    static SupplierEntity from(Supplier supplier) {
        var entity = new SupplierEntity();
        entity.setId(supplier.id());
        entity.update(supplier);
        return entity;
    }

    /** Copies everything but the id and the audit. */
    void update(Supplier supplier) {
        setIdentificationType(supplier.identification().type());
        setIdentificationNumber(supplier.identification().number());
        setLegalName(supplier.legalName());
        setTradeName(supplier.tradeName());
        setContactName(supplier.contact().name());
        setPhone(supplier.contact().phone());
        setEmail(supplier.contact().email());
        setAddress(supplier.contact().address());
        setCreditDays(supplier.creditDays());
        setNotes(supplier.notes());
        setActive(supplier.active());
    }

    Supplier toDomain() {
        return new Supplier(
                id,
                new Identification(identificationType, identificationNumber),
                legalName,
                tradeName,
                new Contact(contactName, phone, email, address),
                creditDays,
                notes,
                active,
                new Audit(createdBy, createdAt, updatedBy, updatedAt));
    }
}
