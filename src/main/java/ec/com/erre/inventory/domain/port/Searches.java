package ec.com.erre.inventory.domain.port;

/** Rules shared by every paged search: the page, its size and the free text filter. */
public final class Searches {

    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 100;

    private Searches() {}

    /** The page is zero-based; the size goes from 1 to {@value #MAX_SIZE}. */
    public static void checkPage(int page, int size) {
        if (page < 0) {
            throw new IllegalArgumentException("Page must not be negative");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw new IllegalArgumentException("Size must be between 1 and " + MAX_SIZE);
        }
    }

    /** A blank text does not filter. */
    public static String text(String text) {
        return text == null || text.isBlank() ? null : text;
    }
}
