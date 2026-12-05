package ec.com.erre.inventory.domain.port;

import ec.com.erre.inventory.domain.Purchase;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Purchases with their lines. Implemented by the infrastructure. */
public interface PurchaseRepository {

    /** Newest first: by date, then by number. */
    ResultPage<Purchase> search(PurchaseSearch search);

    Optional<Purchase> findById(UUID id);

    /** The purchase, locked until the transaction ends (to pay it or to void its payments). */
    Optional<Purchase> lock(UUID id);

    /** What is owed to each supplier, by nearest due date; overdue means due before today. */
    List<Payable> payables(LocalDate today);

    /** Creates the purchase (and gives it its number) or replaces it with its lines. */
    Purchase save(Purchase purchase);
}
