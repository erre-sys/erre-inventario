package ec.com.erre.inventory.application;

import ec.com.erre.inventory.domain.Item;
import ec.com.erre.inventory.domain.ItemRef;
import ec.com.erre.inventory.domain.Lot;
import ec.com.erre.inventory.domain.LotAlreadyUsedException;
import ec.com.erre.inventory.domain.LotInfo;
import ec.com.erre.inventory.domain.Movement.DocumentRef;
import ec.com.erre.inventory.domain.port.LotRepository;
import ec.com.erre.inventory.domain.port.ResultPage;
import ec.com.erre.inventory.domain.port.Searches;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lots of the items with lots: what enters with its expiry, and what leaves from the lot that
 * expires first (FEFO). The stock without lot (adjustments, or what an item had before it had lots)
 * leaves after the lots, so the lots never add up to more than the stock. The other use cases call
 * it inside their transaction, with the stock row of the item locked.
 */
@Service
@Transactional(readOnly = true)
public class LotService {

    private final LotRepository lots;
    private final Clock clock;
    private final ZoneId zone;

    public LotService(LotRepository lots, Clock clock, ZoneId zone) {
        this.lots = lots;
        this.clock = clock;
        this.zone = zone;
    }

    /**
     * Lots with something left, the one that expires first first.
     *
     * @param expiringBy only lots that expire on or before this day; null for all
     */
    public ResultPage<Lot> list(UUID itemId, LocalDate expiringBy, int page, int size) {
        Searches.checkPage(page, size);
        return lots.search(itemId, expiringBy, page, size);
    }

    /** A new lot of what entered, received today. */
    void receive(Item item, BigDecimal quantity, LotInfo info, DocumentRef source) {
        lots.save(
                Lot.received(
                        ItemRef.of(item),
                        item.stockUnit(),
                        info,
                        LocalDate.now(clock.withZone(zone)),
                        quantity,
                        source));
    }

    /** What leaves, taken from the lots that expire first; the rest is stock without lot. */
    void release(Item item, BigDecimal quantity) {
        if (!item.tracksLots()) {
            return;
        }
        var left = quantity;
        for (var lot : lots.available(item.id())) {
            if (left.signum() == 0) {
                break;
            }
            var taken = left.min(lot.quantity());
            lots.save(lot.take(taken));
            left = left.subtract(taken);
        }
    }

    /**
     * Empties the lots a voided document brought.
     *
     * @throws LotAlreadyUsedException if part of one already left: nothing changes
     */
    void takeBack(DocumentRef source) {
        var brought = lots.bySource(source.type(), source.id());
        for (var lot : brought) {
            if (!lot.untouched()) {
                throw new LotAlreadyUsedException(lot.item().name(), lot.info().expiryDate());
            }
        }
        brought.forEach(lot -> lots.save(lot.take(lot.quantity())));
    }
}
