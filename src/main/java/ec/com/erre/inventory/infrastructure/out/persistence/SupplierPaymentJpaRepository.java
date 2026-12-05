package ec.com.erre.inventory.infrastructure.out.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

interface SupplierPaymentJpaRepository
        extends JpaRepository<SupplierPaymentEntity, UUID>,
                JpaSpecificationExecutor<SupplierPaymentEntity> {

    @Override
    @EntityGraph(attributePaths = {"supplier", "allocations", "allocations.purchase"})
    Optional<SupplierPaymentEntity> findById(UUID id);

    @Override
    @EntityGraph(attributePaths = "supplier")
    Page<SupplierPaymentEntity> findAll(
            Specification<SupplierPaymentEntity> spec, Pageable pageable);

    @Query(value = "select nextval('supplier_payment_number_seq')", nativeQuery = true)
    long nextNumber();
}
