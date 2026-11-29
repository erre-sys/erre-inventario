package ec.com.erre.inventory.infrastructure.in.rest;

import ec.com.erre.inventory.application.NewSupplier;
import ec.com.erre.inventory.domain.IdentificationType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code POST /suppliers} (contract: {@code SupplierCreate}). Unknown fields are rejected.
 * The format of the number by type is checked by the use case.
 */
record SupplierCreateRequest(
        @NotNull(message = "{field.required}") IdentificationType identificationType,
        @NotNull(message = "{field.required}")
                @Pattern(
                        regexp = ApiPatterns.IDENTIFICATION_NUMBER,
                        message = "{supplier.identificationNumber.invalid}")
                String identificationNumber,
        @NotBlank(message = "{field.required}")
                @Size(max = 120, message = "{supplier.legalName.invalid}")
                String legalName,
        @Size(min = 1, max = 120, message = "{supplier.tradeName.invalid}")
                @Pattern(regexp = ApiPatterns.NOT_BLANK, message = "{supplier.tradeName.invalid}")
                String tradeName,
        @Size(min = 1, max = 80, message = "{supplier.contactName.invalid}")
                @Pattern(regexp = ApiPatterns.NOT_BLANK, message = "{supplier.contactName.invalid}")
                String contactName,
        @Pattern(regexp = ApiPatterns.PHONE, message = "{supplier.phone.invalid}") String phone,
        @Email(message = "{supplier.email.invalid}")
                @Size(max = 120, message = "{supplier.email.invalid}")
                String email,
        @Size(min = 1, max = 200, message = "{supplier.address.invalid}")
                @Pattern(regexp = ApiPatterns.NOT_BLANK, message = "{supplier.address.invalid}")
                String address,
        @Min(value = 0, message = "{supplier.creditDays.invalid}")
                @Max(value = 365, message = "{supplier.creditDays.invalid}")
                Integer creditDays,
        @Size(min = 1, max = 500, message = "{supplier.notes.invalid}")
                @Pattern(regexp = ApiPatterns.NOT_BLANK, message = "{supplier.notes.invalid}")
                String notes) {

    NewSupplier toNewSupplier() {
        return new NewSupplier(
                identificationType,
                identificationNumber,
                legalName,
                tradeName,
                contactName,
                phone,
                email,
                address,
                creditDays,
                notes);
    }
}
