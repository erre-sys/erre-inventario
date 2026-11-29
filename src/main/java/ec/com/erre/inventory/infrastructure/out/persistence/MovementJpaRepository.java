package ec.com.erre.inventory.infrastructure.out.persistence;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface MovementJpaRepository
        extends JpaRepository<MovementEntity, UUID>, JpaSpecificationExecutor<MovementEntity> {

    @Override
    @EntityGraph(attributePaths = "item")
    Page<MovementEntity> findAll(Specification<MovementEntity> spec, Pageable pageable);
}
