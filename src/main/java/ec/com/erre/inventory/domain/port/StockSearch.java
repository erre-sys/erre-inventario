package ec.com.erre.inventory.domain.port;

import java.util.UUID;

/**
 * A page of the stock list, by item name. Null filters do not filter.
 *
 * @param low only the items below their minimum stock
 */
public record StockSearch(
        String text, UUID categoryId, Boolean low, Boolean active, int page, int size) {

    public StockSearch {
        Searches.checkPage(page, size);
        text = Searches.text(text);
    }
}
