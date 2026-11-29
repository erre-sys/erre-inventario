package ec.com.erre.inventory.domain.port;

/**
 * A page of suppliers, optionally filtered. Null filters do not filter.
 *
 * @param text case-insensitive match on the legal name, the trade name or the identification number
 * @param page zero-based page number
 * @param size page size, from 1 to {@value UnitSearch#MAX_SIZE}
 */
public record SupplierSearch(
        String text, Boolean active, int page, int size, SupplierSort sort, boolean ascending) {

    public SupplierSearch {
        if (page < 0) {
            throw new IllegalArgumentException("Page must not be negative");
        }
        if (size < 1 || size > UnitSearch.MAX_SIZE) {
            throw new IllegalArgumentException("Size must be between 1 and " + UnitSearch.MAX_SIZE);
        }
        if (sort == null) {
            sort = SupplierSort.LEGAL_NAME;
        }
        if (text != null && text.isBlank()) {
            text = null;
        }
    }

    /** First page, default size, every supplier, sorted by legal name. */
    public static SupplierSearch firstPage() {
        return new SupplierSearch(
                null, null, 0, UnitSearch.DEFAULT_SIZE, SupplierSort.LEGAL_NAME, true);
    }
}
