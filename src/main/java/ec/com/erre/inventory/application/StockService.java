package ec.com.erre.inventory.application;

import ec.com.erre.inventory.domain.ItemNotFoundException;
import ec.com.erre.inventory.domain.Movement;
import ec.com.erre.inventory.domain.port.ItemRepository;
import ec.com.erre.inventory.domain.port.MovementRepository;
import ec.com.erre.inventory.domain.port.ResultPage;
import ec.com.erre.inventory.domain.port.StockEntry;
import ec.com.erre.inventory.domain.port.StockRepository;
import ec.com.erre.inventory.domain.port.StockSearch;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reading the stock and the kardex. Permissions are checked by the REST adapter. */
@Service
@Transactional(readOnly = true)
public class StockService {

    private final StockRepository stocks;
    private final MovementRepository movements;
    private final ItemRepository items;

    public StockService(
            StockRepository stocks, MovementRepository movements, ItemRepository items) {
        this.stocks = stocks;
        this.movements = movements;
        this.items = items;
    }

    public ResultPage<StockEntry> list(StockSearch search) {
        return stocks.search(search);
    }

    /** The kardex of an item, newest first; the days are included. */
    public ResultPage<Movement> movements(
            UUID itemId, LocalDate from, LocalDate to, int page, int size) {
        if (items.findById(itemId).isEmpty()) {
            throw new ItemNotFoundException(itemId);
        }
        return movements.findByItem(itemId, from, to, page, size);
    }
}
