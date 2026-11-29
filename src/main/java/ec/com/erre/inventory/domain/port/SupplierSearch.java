package ec.com.erre.inventory.domain.port;

/**
 * A page of suppliers, optionally filtered. Null filters do not filter.
 *
 * @param text case-insensitive match on the legal name, the trade name or the identification number
 * @param page zero-based page number
 * @param size page size, from 1 to {@value Searches#MAX_SIZE}
 */
public record SupplierSearch(
        String text, Boolean active, int page, int size, SupplierSort sort, boolean ascending) {

    public SupplierSearch {
        Searches.checkPage(page, size);
        if (sort == null) {
            sort = SupplierSort.LEGAL_NAME;
        }
        text = Searches.text(text);
    }

    /** First page, default size, every supplier, sorted by legal name. */
    public static SupplierSearch firstPage() {
        return new SupplierSearch(
                null, null, 0, Searches.DEFAULT_SIZE, SupplierSort.LEGAL_NAME, true);
    }
}
