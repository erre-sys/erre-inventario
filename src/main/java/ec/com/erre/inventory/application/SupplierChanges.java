package ec.com.erre.inventory.application;

import ec.com.erre.inventory.domain.IdentificationType;

/**
 * What a merge patch changes in a supplier. Null fields do not change; the optional texts can also
 * be removed. The identification changes with its type and number together.
 */
public record SupplierChanges(
        IdentificationType identificationType,
        String identificationNumber,
        String legalName,
        Change<String> tradeName,
        Change<String> contactName,
        Change<String> phone,
        Change<String> email,
        Change<String> address,
        Integer creditDays,
        Change<String> notes,
        Boolean active) {

    public SupplierChanges {
        tradeName = keepIfNull(tradeName);
        contactName = keepIfNull(contactName);
        phone = keepIfNull(phone);
        email = keepIfNull(email);
        address = keepIfNull(address);
        notes = keepIfNull(notes);
    }

    private static Change<String> keepIfNull(Change<String> change) {
        return change == null ? Change.keep() : change;
    }

    public boolean isEmpty() {
        return identificationType == null
                && identificationNumber == null
                && legalName == null
                && tradeName instanceof Change.Keep
                && contactName instanceof Change.Keep
                && phone instanceof Change.Keep
                && email instanceof Change.Keep
                && address instanceof Change.Keep
                && creditDays == null
                && notes instanceof Change.Keep
                && active == null;
    }
}
