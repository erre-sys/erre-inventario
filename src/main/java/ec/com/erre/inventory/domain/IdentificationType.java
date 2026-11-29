package ec.com.erre.inventory.domain;

import java.util.regex.Pattern;

/**
 * Kind of identification of a supplier, and the format its number must have. Only the format is
 * checked; the check digit of a RUC or a cédula is not verified.
 */
public enum IdentificationType {
    /** Ecuadorian tax id: 13 digits. */
    RUC("\\d{13}"),
    /** Ecuadorian national id: 10 digits. */
    CEDULA("\\d{10}"),
    /** Up to 20 letters and digits. */
    PASSPORT("[A-Z0-9]{1,20}");

    private final Pattern format;

    IdentificationType(String format) {
        this.format = Pattern.compile(format);
    }

    /** True if the number has the format of this type. */
    public boolean accepts(String number) {
        return number != null && format.matcher(number).matches();
    }
}
