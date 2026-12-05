package ec.com.erre.inventory.infrastructure.out.persistence;

import ec.com.erre.inventory.domain.Movement.DocumentType;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface StockLotJpaRepository
        extends JpaRepository<StockLotEntity, UUID>, JpaSpecificationExecutor<StockLotEntity> {

    /** FEFO: the one that expires first, then the one received first. */
    @Query(
            """
            select l from StockLotEntity l join fetch l.item i join fetch i.stockUnit
            where l.item.id = :itemId and l.quantity > 0
            order by l.expiryDate, l.receivedOn, l.createdAt
            """)
    List<StockLotEntity> available(@Param("itemId") UUID itemId);

    @EntityGraph(attributePaths = {"item", "item.stockUnit"})
    List<StockLotEntity> findBySourceTypeAndSourceId(DocumentType sourceType, UUID sourceId);

    @Override
    @EntityGraph(attributePaths = {"item", "item.stockUnit"})
    Page<StockLotEntity> findAll(Specification<StockLotEntity> spec, Pageable pageable);
}
