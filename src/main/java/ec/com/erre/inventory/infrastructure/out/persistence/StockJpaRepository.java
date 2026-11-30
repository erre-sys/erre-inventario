package ec.com.erre.inventory.infrastructure.out.persistence;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface StockJpaRepository
        extends JpaRepository<StockEntity, UUID>, JpaSpecificationExecutor<StockEntity> {

    /** SELECT ... FOR UPDATE: the row stays locked until the transaction ends. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from StockEntity s where s.itemId = :itemId")
    Optional<StockEntity> findForUpdate(@Param("itemId") UUID itemId);

    @Override
    @EntityGraph(attributePaths = {"item", "item.category", "item.stockUnit"})
    Page<StockEntity> findAll(Specification<StockEntity> spec, Pageable pageable);
}
