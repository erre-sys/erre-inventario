package ec.com.erre.inventory.domain;

import java.util.UUID;

/**
 * Who the business buys from. Not tied to items: what each supplier sells comes from the purchases.
 * Never deleted: an inactive supplier keeps its history, but new purchases cannot use it.
 *
 * @param identification required and unique across suppliers
 * @param legalName razón social
 * @param tradeName nombre comercial; optional
 * @param contact how to reach them; {@link Contact#NONE} without any data
 * @param creditDays days given to pay, from 0 (cash) to {@value #CREDIT_DAYS_MAX}
 * @param notes optional
 * @param audit who created and changed it; null for a supplier that has not been stored yet
 */
public record Supplier(
        UUID id,
        Identification identification,
        String legalName,
        String tradeName,
        Contact contact,
        int creditDays,
        String notes,
        boolean active,
        Audit audit) {

    public static final int LEGAL_NAME_MAX = 120;
    public static final int TRADE_NAME_MAX = 120;
    public static final int NOTES_MAX = 500;
    public static final int CREDIT_DAYS_MAX = 365;

    public Supplier {
        if (id == null || identification == null || contact == null) {
            throw new IllegalArgumentException(
                    "Supplier id, identification and contact are required");
        }
        Texts.checkRequired(legalName, LEGAL_NAME_MAX, "Legal name");
        Texts.checkOptional(tradeName, TRADE_NAME_MAX, "Trade name");
        Texts.checkOptional(notes, NOTES_MAX, "Notes");
        if (creditDays < 0 || creditDays > CREDIT_DAYS_MAX) {
            throw new IllegalArgumentException(
                    "Credit days must be between 0 and " + CREDIT_DAYS_MAX);
        }
    }

    /** A new, active supplier. */
    public static Supplier create(
            UUID id,
            Identification identification,
            String legalName,
            String tradeName,
            Contact contact,
            int creditDays,
            String notes) {
        return new Supplier(
                id, identification, legalName, tradeName, contact, creditDays, notes, true, null);
    }

    public Supplier withIdentification(Identification newIdentification) {
        return new Supplier(
                id,
                newIdentification,
                legalName,
                tradeName,
                contact,
                creditDays,
                notes,
                active,
                audit);
    }

    public Supplier withLegalName(String newLegalName) {
        return new Supplier(
                id,
                identification,
                newLegalName,
                tradeName,
                contact,
                creditDays,
                notes,
                active,
                audit);
    }

    /** Sets or, with null, removes the trade name. */
    public Supplier withTradeName(String newTradeName) {
        return new Supplier(
                id,
                identification,
                legalName,
                newTradeName,
                contact,
                creditDays,
                notes,
                active,
                audit);
    }

    public Supplier withContact(Contact newContact) {
        return new Supplier(
                id,
                identification,
                legalName,
                tradeName,
                newContact,
                creditDays,
                notes,
                active,
                audit);
    }

    public Supplier withCreditDays(int newCreditDays) {
        return new Supplier(
                id,
                identification,
                legalName,
                tradeName,
                contact,
                newCreditDays,
                notes,
                active,
                audit);
    }

    /** Sets or, with null, removes the notes. */
    public Supplier withNotes(String newNotes) {
        return new Supplier(
                id,
                identification,
                legalName,
                tradeName,
                contact,
                creditDays,
                newNotes,
                active,
                audit);
    }

    public Supplier withActive(boolean newActive) {
        return new Supplier(
                id,
                identification,
                legalName,
                tradeName,
                contact,
                creditDays,
                notes,
                newActive,
                audit);
    }
}
