package ec.com.erre.inventory.domain;

/** Checks shared by the text fields of the domain. */
final class Texts {

    private Texts() {}

    /** A required text: not null, not blank, up to {@code max} characters. */
    static void checkRequired(String value, int max, String field) {
        if (value == null || value.isBlank() || value.length() > max) {
            throw new IllegalArgumentException(
                    field + " is required, up to " + max + " characters");
        }
    }

    /** An optional text: null, or not blank and up to {@code max} characters. */
    static void checkOptional(String value, int max, String field) {
        if (value != null && (value.isBlank() || value.length() > max)) {
            throw new IllegalArgumentException(
                    field + " must not be blank, up to " + max + " characters");
        }
    }
}
