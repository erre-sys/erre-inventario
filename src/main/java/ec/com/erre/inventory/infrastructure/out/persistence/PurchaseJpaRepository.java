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

interface PurchaseJpaRepository
        extends JpaRepository<PurchaseEntity, UUID>, JpaSpecificationExecutor<PurchaseEntity> {

    @Override
    @EntityGraph(attributePaths = {"supplier", "lines", "lines.item"})
    Optional<PurchaseEntity> findById(UUID id);

    /** Only the supplier is joined; the lines of the page come in batches. */
    @Override
    @EntityGraph(attributePaths = "supplier")
    Page<PurchaseEntity> findAll(Specification<PurchaseEntity> spec, Pageable pageable);

    @Query(value = "select nextval('purchase_number_seq')", nativeQuery = true)
    long nextNumber();
}
