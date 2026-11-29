package ec.com.erre.inventory.infrastructure.out.persistence;

import ec.com.erre.inventory.domain.IdentificationType;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface SupplierJpaRepository
        extends JpaRepository<SupplierEntity, UUID>, JpaSpecificationExecutor<SupplierEntity> {

    boolean existsByIdentificationTypeAndIdentificationNumber(
            IdentificationType type, String number);

    boolean existsByIdentificationTypeAndIdentificationNumberAndIdNot(
            IdentificationType type, String number, UUID id);
}
