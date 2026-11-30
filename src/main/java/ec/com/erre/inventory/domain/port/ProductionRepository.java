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
}
