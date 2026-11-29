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

interface ProductionJpaRepository
        extends JpaRepository<ProductionEntity, UUID>, JpaSpecificationExecutor<ProductionEntity> {

    @Override
    @EntityGraph(attributePaths = {"item", "consumptions", "consumptions.item"})
    Optional<ProductionEntity> findById(UUID id);

    @Override
    @EntityGraph(attributePaths = "item")
    Page<ProductionEntity> findAll(Specification<ProductionEntity> spec, Pageable pageable);

    @Query(value = "select nextval('production_number_seq')", nativeQuery = true)
    long nextNumber();
}
