package ec.com.erre.inventory.application;

/**
 * A field of the request is well formed but cannot be used: it points to something that does not
 * exist or is inactive, or it does not apply. The REST adapter answers 400 for that field.
 */
public class InvalidFieldException extends RuntimeException {

    /** Why the field cannot be used. */
    public enum Reason {
        NOT_FOUND,
        INACTIVE,
        NOT_APPLICABLE,
        EXCEEDS_GROSS,
        /** Missing, although another field of the request needs it. */
        REQUIRED,
        /** Does not have the format its type asks for (an identification number). */
        INVALID_FORMAT,
        /** A physical count equal to the stock: there is nothing to adjust. */
        SAME_AS_STOCK,
        /** More than what is still owed of a purchase. */
        EXCEEDS_BALANCE,
        /** The same thing twice in one request. */
        DUPLICATE
    }

    private final String field;
    private final Reason reason;

    public InvalidFieldException(String field, Reason reason) {
        super("Invalid field " + field + ": " + reason);
        this.field = field;
        this.reason = reason;
    }

    public String field() {
        return field;
    }

    public Reason reason() {
        return reason;
    }
}
