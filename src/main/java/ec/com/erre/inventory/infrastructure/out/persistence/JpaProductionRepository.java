package ec.com.erre.inventory.infrastructure.out.persistence;

import ec.com.erre.inventory.domain.Production;
import ec.com.erre.inventory.domain.port.ProductionRepository;
import ec.com.erre.inventory.domain.port.ResultPage;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Adapter: productions with JPA. A new production takes the next consecutive number. */
@Repository
@Transactional(readOnly = true)
class JpaProductionRepository implements ProductionRepository {

    private final ProductionJpaRepository productions;
    private final ItemJpaRepository items;

    JpaProductionRepository(ProductionJpaRepository productions, ItemJpaRepository items) {
        this.productions = productions;
        this.items = items;
    }

    @Override
    public ResultPage<Production> search(UUID itemId, int page, int size) {
        Specification<ProductionEntity> spec =
                (root, query, cb) ->
                        itemId == null
                                ? cb.conjunction()
                                : cb.equal(root.get("item").get("id"), itemId);
        var sort = Sort.by(Sort.Direction.DESC, "createdAt", "number");
        var result = productions.findAll(spec, PageRequest.of(page, size, sort));
        return new ResultPage<>(
                result.getContent().stream().map(ProductionEntity::toDomain).toList(),
                page,
                size,
                result.getTotalElements());
    }

    @Override
    public Optional<Production> findById(UUID id) {
        return productions.findById(id).map(ProductionEntity::toDomain);
    }

    /** Must run inside the transaction that moved the stock. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Production add(Production production) {
        var entity = new ProductionEntity();
        entity.setId(production.id());
        entity.setNumber(productions.nextNumber());
        entity.setItem(items.getReferenceById(production.item().id()));
        entity.setQuantity(production.quantity());
        entity.setNote(production.note());
        entity.setPortionSize(production.portionSize());
        var line = 1;
        for (var used : production.consumptions()) {
            entity.getConsumptions()
                    .add(
                            ConsumptionEmbeddable.from(
                                    line++, used, items.getReferenceById(used.item().id())));
        }
        return productions.saveAndFlush(entity).toDomain();
    }
}
