package ec.com.erre.inventory.infrastructure.in.rest;

import ec.com.erre.inventory.domain.IdentificationType;
import ec.com.erre.inventory.domain.Supplier;
import java.time.Instant;
import java.util.UUID;

/** A supplier as the API returns it (contract: {@code Supplier}). */
record SupplierResponse(
        UUID id,
        IdentificationType identificationType,
        String identificationNumber,
        String legalName,
        String tradeName,
        String contactName,
        String phone,
        String email,
        String address,
        int creditDays,
        String notes,
        boolean active,
        String createdBy,
        Instant createdAt,
        String updatedBy,
        Instant updatedAt) {

    static SupplierResponse from(Supplier supplier) {
        var audit = supplier.audit();
        var contact = supplier.contact();
        return new SupplierResponse(
                supplier.id(),
                supplier.identification().type(),
                supplier.identification().number(),
                supplier.legalName(),
                supplier.tradeName(),
                contact.name(),
                contact.phone(),
                contact.email(),
                contact.address(),
                supplier.creditDays(),
                supplier.notes(),
                supplier.active(),
                audit == null ? null : audit.createdBy(),
                audit == null ? null : audit.createdAt(),
                audit == null ? null : audit.updatedBy(),
                audit == null ? null : audit.updatedAt());
    }
}
