package ec.com.erre.inventory.application;

import ec.com.erre.inventory.domain.IdentificationType;

/**
 * Data to create a supplier. Texts are stripped; a blank optional text counts as missing.
 *
 * @param identificationNumber must have the format of its type
 * @param creditDays null means 0 (cash)
 */
public record NewSupplier(
        IdentificationType identificationType,
        String identificationNumber,
        String legalName,
        String tradeName,
        String contactName,
        String phone,
        String email,
        String address,
        Integer creditDays,
        String notes) {}
