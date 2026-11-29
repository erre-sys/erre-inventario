package ec.com.erre.inventory.domain.port;

import ec.com.erre.inventory.domain.Stock;
import java.util.UUID;

/** Stock of the items. Implemented by the infrastructure. */
public interface StockRepository {

    /**
     * The stock of an item, locked until the transaction ends, so two movements of the same item
     * cannot overwrite each other. Lock several items in the order of their ids.
     */
    Stock lock(UUID itemId);

    Stock save(Stock stock);

    ResultPage<StockEntry> search(StockSearch search);
}
