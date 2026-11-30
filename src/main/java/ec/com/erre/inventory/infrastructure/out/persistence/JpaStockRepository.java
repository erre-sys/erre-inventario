package ec.com.erre.inventory.infrastructure.out.persistence;

import ec.com.erre.inventory.domain.Stock;
import ec.com.erre.inventory.domain.port.ResultPage;
import ec.com.erre.inventory.domain.port.StockEntry;
import ec.com.erre.inventory.domain.port.StockRepository;
import ec.com.erre.inventory.domain.port.StockSearch;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Adapter: stock of the items with JPA; the row of an item is locked while it moves. */
@Repository
@Transactional(readOnly = true)
class JpaStockRepository implements StockRepository {

    private final StockJpaRepository stocks;

    JpaStockRepository(StockJpaRepository stocks) {
        this.stocks = stocks;
    }

    /** Must run inside the transaction of the use case, which holds the lock. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Stock lock(UUID itemId) {
        return stocks.findForUpdate(itemId)
                .map(StockEntity::toDomain)
                .orElseThrow(() -> new IllegalStateException("No stock row for item " + itemId));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Stock save(Stock stock) {
        var entity =
                stocks.findById(stock.itemId())
                        .orElseThrow(() ->
                                new IllegalStateException("No stock row for " + stock.itemId()));
        entity.update(stock);
        return stocks.saveAndFlush(entity).toDomain();
    }

    /** By item name, then id, so pages are stable. */
    @Override
    public ResultPage<StockEntry> search(StockSearch search) {
        var sort = Sort.by("item.name").and(Sort.by("itemId"));
        var page =
                stocks.findAll(
                        matching(search), PageRequest.of(search.page(), search.size(), sort));
        return new ResultPage<>(
                page.getContent().stream().map(JpaStockRepository::entry).toList(),
                search.page(),
                search.size(),
                page.getTotalElements());
    }

    private static StockEntry entry(StockEntity entity) {
        var item = entity.getItem();
        return new StockEntry(
                entity.toDomain(),
                item.getName(),
                item.getKind(),
                item.getCategory().getName(),
                item.getStockUnit().getCode(),
                item.getStockUnit().getDimension(),
                item.getMinimumStock(),
                item.isActive());
    }

    private static Specification<StockEntity> matching(StockSearch search) {
        return (root, query, cb) -> {
            var item = root.get("item");
            var predicates = new ArrayList<Predicate>();
            if (search.categoryId() != null) {
                predicates.add(cb.equal(item.get("category").get("id"), search.categoryId()));
            }
            if (search.active() != null) {
                predicates.add(cb.equal(item.get("active"), search.active()));
            }
            if (Boolean.TRUE.equals(search.low())) {
                predicates.add(
                        cb.lessThan(root.get("quantity"), item.<BigDecimal>get("minimumStock")));
            } else if (Boolean.FALSE.equals(search.low())) {
                predicates.add(
                        cb.greaterThanOrEqualTo(
                                root.get("quantity"), item.<BigDecimal>get("minimumStock")));
            }
            if (search.text() != null) {
                var pattern =
                        "%"
                                + UnitSpecifications.escapeLike(
                                        search.text().toLowerCase(Locale.ROOT))
                                + "%";
                predicates.add(cb.like(cb.lower(item.get("name")), pattern, '\\'));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
