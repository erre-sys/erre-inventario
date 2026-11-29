package ec.com.erre.inventory.domain.port;

import ec.com.erre.inventory.domain.Purchase;
import java.util.Optional;
import java.util.UUID;

/** Purchases with their lines. Implemented by the infrastructure. */
public interface PurchaseRepository {

    /** Newest first: by date, then by number. */
    ResultPage<Purchase> search(PurchaseSearch search);

    Optional<Purchase> findById(UUID id);

    /** Creates the purchase (and gives it its number) or replaces it with its lines. */
    Purchase save(Purchase purchase);
}
