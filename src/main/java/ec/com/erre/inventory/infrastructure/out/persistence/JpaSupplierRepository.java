package ec.com.erre.inventory.infrastructure.out.persistence;

import ec.com.erre.inventory.domain.Identification;
import ec.com.erre.inventory.domain.Supplier;
import ec.com.erre.inventory.domain.port.ResultPage;
import ec.com.erre.inventory.domain.port.SupplierRepository;
import ec.com.erre.inventory.domain.port.SupplierSearch;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adapter: implements the supplier port with JPA. */
@Repository
@Transactional(readOnly = true)
class JpaSupplierRepository implements SupplierRepository {

    private final SupplierJpaRepository suppliers;

    JpaSupplierRepository(SupplierJpaRepository suppliers) {
        this.suppliers = suppliers;
    }

    /**
     * Sorted by the requested field, then by legal name and id, so pages are stable. Suppliers
     * without a trade name go last when sorting by it.
     */
    @Override
    public ResultPage<Supplier> search(SupplierSearch search) {
        var direction = search.ascending() ? Sort.Direction.ASC : Sort.Direction.DESC;
        var first =
                switch (search.sort()) {
                    case LEGAL_NAME -> Sort.by(direction, "legalName");
                    case TRADE_NAME -> Sort.by(new Sort.Order(direction, "tradeName").nullsLast());
                };
        var sort = first.and(Sort.by("legalName")).and(Sort.by("id"));
        var page =
                suppliers.findAll(
                        SupplierSpecifications.matching(search),
                        PageRequest.of(search.page(), search.size(), sort));
        return new ResultPage<>(
                page.getContent().stream().map(SupplierEntity::toDomain).toList(),
                search.page(),
                search.size(),
                page.getTotalElements());
    }

    @Override
    public Optional<Supplier> findById(UUID id) {
        return suppliers.findById(id).map(SupplierEntity::toDomain);
    }

    @Override
    public boolean existsByIdentification(Identification identification, UUID excludedId) {
        return excludedId == null
                ? suppliers.existsByIdentificationTypeAndIdentificationNumber(
                        identification.type(), identification.number())
                : suppliers.existsByIdentificationTypeAndIdentificationNumberAndIdNot(
                        identification.type(), identification.number(), excludedId);
    }

    /** Creates the supplier, or updates an existing one. Flushes so the audit is in the result. */
    @Override
    @Transactional
    public Supplier save(Supplier supplier) {
        var entity =
                suppliers
                        .findById(supplier.id())
                        .map(existing -> {
                            existing.update(supplier);
                            return existing;
                        })
                        .orElseGet(() -> SupplierEntity.from(supplier));
        return suppliers.saveAndFlush(entity).toDomain();
    }
}
