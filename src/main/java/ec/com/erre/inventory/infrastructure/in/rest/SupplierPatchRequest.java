package ec.com.erre.inventory.infrastructure.in.rest;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import ec.com.erre.inventory.application.Change;
import ec.com.erre.inventory.application.SupplierChanges;
import ec.com.erre.inventory.domain.IdentificationType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.HashSet;
import java.util.Set;

/**
 * Body of {@code PATCH /suppliers/{id}}, a JSON Merge Patch (contract: {@code SupplierPatch}). A
 * missing field does not change. An explicit null removes the optional texts and is rejected for
 * the other fields. The type and the number of the identification come together; the use case
 * answers for the one that is missing.
 */
class SupplierPatchRequest {

    private static final String TRADE_NAME = "tradeName";
    private static final String CONTACT_NAME = "contactName";
    private static final String PHONE = "phone";
    private static final String EMAIL = "email";
    private static final String ADDRESS = "address";
    private static final String NOTES = "notes";

    /** The removable fields that are in the body, even with null. */
    private final Set<String> present = new HashSet<>();

    private IdentificationType identificationType;

    @Pattern(
            regexp = ApiPatterns.IDENTIFICATION_NUMBER,
            message = "{supplier.identificationNumber.invalid}")
    private String identificationNumber;

    @Size(min = 1, max = 120, message = "{supplier.legalName.invalid}")
    @Pattern(regexp = ApiPatterns.NOT_BLANK, message = "{supplier.legalName.invalid}")
    private String legalName;

    @Size(min = 1, max = 120, message = "{supplier.tradeName.invalid}")
    @Pattern(regexp = ApiPatterns.NOT_BLANK, message = "{supplier.tradeName.invalid}")
    private String tradeName;

    @Size(min = 1, max = 80, message = "{supplier.contactName.invalid}")
    @Pattern(regexp = ApiPatterns.NOT_BLANK, message = "{supplier.contactName.invalid}")
    private String contactName;

    @Pattern(regexp = ApiPatterns.PHONE, message = "{supplier.phone.invalid}")
    private String phone;

    @Email(message = "{supplier.email.invalid}")
    @Size(max = 120, message = "{supplier.email.invalid}")
    private String email;

    @Size(min = 1, max = 200, message = "{supplier.address.invalid}")
    @Pattern(regexp = ApiPatterns.NOT_BLANK, message = "{supplier.address.invalid}")
    private String address;

    @Min(value = 0, message = "{supplier.creditDays.invalid}")
    @Max(value = 365, message = "{supplier.creditDays.invalid}")
    private Integer creditDays;

    @Size(min = 1, max = 500, message = "{supplier.notes.invalid}")
    @Pattern(regexp = ApiPatterns.NOT_BLANK, message = "{supplier.notes.invalid}")
    private String notes;

    private Boolean active;

    @JsonSetter(nulls = Nulls.FAIL)
    void setIdentificationType(IdentificationType identificationType) {
        this.identificationType = identificationType;
    }

    @JsonSetter(nulls = Nulls.FAIL)
    void setIdentificationNumber(String identificationNumber) {
        this.identificationNumber = identificationNumber;
    }

    @JsonSetter(nulls = Nulls.FAIL)
    void setLegalName(String legalName) {
        this.legalName = legalName;
    }

    /** Called only when the field is in the body; null means remove it. */
    @JsonSetter
    void setTradeName(String tradeName) {
        this.tradeName = tradeName;
        present.add(TRADE_NAME);
    }

    @JsonSetter
    void setContactName(String contactName) {
        this.contactName = contactName;
        present.add(CONTACT_NAME);
    }

    @JsonSetter
    void setPhone(String phone) {
        this.phone = phone;
        present.add(PHONE);
    }

    @JsonSetter
    void setEmail(String email) {
        this.email = email;
        present.add(EMAIL);
    }

    @JsonSetter
    void setAddress(String address) {
        this.address = address;
        present.add(ADDRESS);
    }

    @JsonSetter(nulls = Nulls.FAIL)
    void setCreditDays(Integer creditDays) {
        this.creditDays = creditDays;
    }

    @JsonSetter
    void setNotes(String notes) {
        this.notes = notes;
        present.add(NOTES);
    }

    @JsonSetter(nulls = Nulls.FAIL)
    void setActive(Boolean active) {
        this.active = active;
    }

    boolean isEmpty() {
        return identificationType == null
                && identificationNumber == null
                && legalName == null
                && present.isEmpty()
                && creditDays == null
                && active == null;
    }

    SupplierChanges toChanges() {
        return new SupplierChanges(
                identificationType,
                identificationNumber,
                legalName,
                change(TRADE_NAME, tradeName),
                change(CONTACT_NAME, contactName),
                change(PHONE, phone),
                change(EMAIL, email),
                change(ADDRESS, address),
                creditDays,
                change(NOTES, notes),
                active);
    }

    private Change<String> change(String field, String value) {
        if (!present.contains(field)) {
            return Change.keep();
        }
        return value == null ? Change.remove() : Change.to(value);
    }
}
