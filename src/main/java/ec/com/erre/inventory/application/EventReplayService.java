package ec.com.erre.inventory.application;

import ec.com.erre.inventory.domain.port.ItemRepository;
import ec.com.erre.inventory.domain.port.ItemSearch;
import ec.com.erre.inventory.domain.port.ItemSort;
import ec.com.erre.inventory.domain.port.Searches;
import ec.com.erre.inventory.domain.port.StockRepository;
import ec.com.erre.inventory.domain.port.StockSearch;
import ec.com.erre.inventory.domain.port.UnitRepository;
import ec.com.erre.inventory.domain.port.UnitSearch;
import ec.com.erre.inventory.domain.port.UnitSort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The initial load of the services that keep a copy of the units and items (erre-recetas): it
 * publishes the current state of every unit, item and its costs. Publishing it again is harmless:
 * each event carries the whole state, and the receiver keeps the newest one.
 */
@Service
public class EventReplayService {

    /** How many of each were published. */
    public record Replayed(int units, int items, int costs) {}

    private final UnitRepository units;
    private final ItemRepository items;
    private final StockRepository stocks;
    private final InventoryEvents events;

    public EventReplayService(
            UnitRepository units,
            ItemRepository items,
            StockRepository stocks,
            InventoryEvents events) {
        this.units = units;
        this.items = items;
        this.stocks = stocks;
        this.events = events;
    }

    /** Units first (items refer to them), then items and costs; active and inactive alike. */
    @Transactional
    public Replayed replay() {
        int unitCount = 0;
        for (int page = 0; ; page++) {
            var result =
                    units.search(
                            new UnitSearch(
                                    null,
                                    null,
                                    null,
                                    page,
                                    Searches.MAX_SIZE,
                                    UnitSort.CODE,
                                    true));
            result.content().forEach(events::unitChanged);
            unitCount += result.content().size();
            if (result.content().size() < Searches.MAX_SIZE) {
                break;
            }
        }
        int itemCount = 0;
        for (int page = 0; ; page++) {
            var result =
                    items.search(
                            new ItemSearch(
                                    null,
                                    null,
                                    null,
                                    null,
                                    page,
                                    Searches.MAX_SIZE,
                                    ItemSort.NAME,
                                    true));
            result.content().forEach(events::itemChanged);
            itemCount += result.content().size();
            if (result.content().size() < Searches.MAX_SIZE) {
                break;
            }
        }
        int costCount = 0;
        for (int page = 0; ; page++) {
            var result =
                    stocks.search(new StockSearch(null, null, null, null, page, Searches.MAX_SIZE));
            result.content().forEach(entry -> events.costIs(entry.stock()));
            costCount += result.content().size();
            if (result.content().size() < Searches.MAX_SIZE) {
                break;
            }
        }
        return new Replayed(unitCount, itemCount, costCount);
    }
}
