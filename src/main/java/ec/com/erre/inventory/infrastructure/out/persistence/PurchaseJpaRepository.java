package ec.com.erre.inventory.infrastructure.out.persistence;

import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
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

    /** SELECT ... FOR UPDATE, with its lines. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PurchaseEntity p where p.id = :id")
    Optional<PurchaseEntity> findForUpdate(@Param("id") UUID id);

    /** Per supplier: purchases still owed, balance, overdue balance and nearest due date. */
    @Query(
            """
            select p.supplier.id, p.supplier.legalName, count(p), sum(p.total - p.paid),
                   sum(case when p.dueDate < :today then p.total - p.paid
                            else cast(0 as BigDecimal) end),
                   min(p.dueDate)
            from PurchaseEntity p
            where p.status = ec.com.erre.inventory.domain.PurchaseStatus.CONFIRMED
              and p.paid < p.total
            group by p.supplier.id, p.supplier.legalName
            order by min(p.dueDate), p.supplier.legalName
            """)
    List<Object[]> payables(@Param("today") LocalDate today);
}
