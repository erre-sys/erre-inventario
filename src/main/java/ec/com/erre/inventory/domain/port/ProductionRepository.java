package ec.com.erre.inventory.domain.port;

import ec.com.erre.inventory.domain.Production;
import java.util.Optional;
import java.util.UUID;

/** Productions with their consumptions. Implemented by the infrastructure. */
public interface ProductionRepository {

    /** Newest first; {@code itemId} (may be null) filters by the item produced. */
    ResultPage<Production> search(UUID itemId, int page, int size);

    Optional<Production> findById(UUID id);

    /** Stores a new production and gives it its number. */
    Production add(Production production);

    /** The production a batch of erre-recetas became, if it was already produced. */
    Optional<Production> findByRecipeBatch(UUID recipeBatchId);

    /**
     * Records which batch of erre-recetas a production came from. A batch can become only one
     * production: a second one fails, as a last defence against applying it twice.
     */
    void linkToRecipeBatch(UUID productionId, UUID recipeBatchId);
}
