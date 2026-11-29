package ec.com.erre.inventory.infrastructure.in.rest;

/**
 * The {@code sort} parameter of a list: a field and an optional direction ({@code name,desc}). Its
 * format is validated with a pattern before it is parsed.
 */
record SortParam(String field, boolean ascending) {

    static SortParam parse(String sort) {
        var parts = sort.split(",");
        return new SortParam(parts[0], parts.length == 1 || "asc".equals(parts[1]));
    }
}
