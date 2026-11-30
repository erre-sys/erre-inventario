package ec.com.erre.inventory.infrastructure.in.rest;

/** Formats from the contract, shared by the request validations. */
final class ApiPatterns {

    /** {@code UnitCodeValue}: lowercase, digits, hyphen or underscore; 1 to 20 characters. */
    static final String UNIT_CODE = "^[a-z0-9][a-z0-9_-]{0,19}$";

    /** {@code BaseFactor}: up to 12 integer digits and 6 decimals. */
    static final String BASE_FACTOR = "^\\d{1,12}(\\.\\d{1,6})?$";

    /** {@code QuantityValue}: non-negative, up to 12 integer digits and 3 decimals. */
    static final String QUANTITY = "^\\d{1,12}(\\.\\d{1,3})?$";

    /** Sort parameter of the unit list: field and optional direction. */
    static final String UNIT_SORT = "^(code|name|dimension)(,(asc|desc))?$";

    /** Sort parameter of the item list. */
    static final String ITEM_SORT = "^(name|kind)(,(asc|desc))?$";

    /** {@code GramsPerUnit}: up to 6 integer digits and 3 decimals. */
    static final String GRAMS_PER_UNIT = "^\\d{1,6}(\\.\\d{1,3})?$";

    /** Sort parameter of the supplier list. */
    static final String SUPPLIER_SORT = "^(legalName|tradeName)(,(asc|desc))?$";

    /** {@code IdentificationNumber}; the format by type is checked by the use case. */
    static final String IDENTIFICATION_NUMBER = "^[A-Za-z0-9]{1,20}$";

    /** {@code Phone}: digits, spaces and {@code + ( ) -}, 6 to 20 characters. */
    static final String PHONE = "^\\+?[0-9 ()-]{6,20}$";

    /** Something other than spaces. */
    static final String NOT_BLANK = ".*\\S.*";

    /** {@code Money}: up to 10 integer digits and 4 decimals. */
    static final String MONEY = "^\\d{1,10}(\\.\\d{1,4})?$";

    /** {@code VatRate}: a percent below 100, up to 2 decimals. */
    static final String VAT_RATE = "^\\d{1,2}(\\.\\d{1,2})?$";

    static final int NAME_MAX = 60;
    static final int ITEM_NAME_MAX = 80;
    static final int NOTE_MAX = 200;

    private ApiPatterns() {}
}
