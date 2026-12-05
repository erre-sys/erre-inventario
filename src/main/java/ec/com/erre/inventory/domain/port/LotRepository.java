package ec.com.erre.inventory.domain.port;

import ec.com.erre.inventory.domain.Lot;
import ec.com.erre.inventory.domain.Movement.DocumentType;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Lots of the items. Implemented by the infrastructure. The lots of an item change only with its
 * stock row locked, so they need no lock of their own.
 */
public interface LotRepository {

    /** The lots of the item with something left, the one that expires first first (FEFO). */
    List<Lot> available(UUID itemId);

    /** The lots a purchase or a production brought. */
    List<Lot> bySource(DocumentType type, UUID sourceId);

    /**
     * Lots with something left, the one that expires first first. Null filters do not filter.
     *
     * @param expiringBy only lots that expire on or before this day
     */
    ResultPage<Lot> search(UUID itemId, LocalDate expiringBy, int page, int size);

    Lot save(Lot lot);
}
