package ec.com.erre.inventory.domain.port;

import ec.com.erre.inventory.domain.Dimension;

/**
 * A page of units, optionally filtered. Null filters do not filter.
 *
 * @param text case-insensitive match on code or name
 * @param page zero-based page number
 * @param size page size, from 1 to {@value Searches#MAX_SIZE}
 */
public record UnitSearch(
        Dimension dimension,
        String text,
        Boolean active,
        int page,
        int size,
        UnitSort sort,
        boolean ascending) {

    public UnitSearch {
        Searches.checkPage(page, size);
        if (sort == null) {
            sort = UnitSort.CODE;
        }
        text = Searches.text(text);
    }

    /** First page, default size, every unit, sorted by code. */
    public static UnitSearch firstPage() {
        return new UnitSearch(null, null, null, 0, Searches.DEFAULT_SIZE, UnitSort.CODE, true);
    }
}
