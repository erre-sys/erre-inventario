package ec.com.erre.inventory.domain.port;

import ec.com.erre.inventory.domain.Movement;
import java.time.LocalDate;
import java.util.UUID;

/** The kardex: movements are only added. Implemented by the infrastructure. */
public interface MovementRepository {

    Movement add(Movement movement);

    /**
     * Movements of an item, newest first.
     *
     * @param from first day included (in the time zone of the business); null for no limit
     * @param to last day included; null for no limit
     */
    ResultPage<Movement> findByItem(UUID itemId, LocalDate from, LocalDate to, int page, int size);
}
