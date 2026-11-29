package ec.com.erre.inventory.domain;

import java.util.Locale;

/**
 * Identification of a supplier: unique across suppliers (type and number together). A passport
 * number is kept in upper case, so the same passport typed in lower case is the same number.
 */
public record Identification(IdentificationType type, String number) {

    public Identification {
        if (type == null || number == null) {
            throw new IllegalArgumentException("Identification type and number are required");
        }
        if (type == IdentificationType.PASSPORT) {
            number = number.toUpperCase(Locale.ROOT);
        }
        if (!type.accepts(number)) {
            throw new IllegalArgumentException(
                    "Identification number does not have the format of a " + type);
        }
    }

    /** For messages: {@code RUC 1790012345001}. */
    @Override
    public String toString() {
        return type + " " + number;
    }
}
