package ec.com.erre.inventory.application;

import ec.com.erre.inventory.application.InvalidFieldException.Reason;
import ec.com.erre.inventory.domain.Contact;
import ec.com.erre.inventory.domain.Identification;
import ec.com.erre.inventory.domain.IdentificationType;
import ec.com.erre.inventory.domain.Supplier;
import ec.com.erre.inventory.domain.SupplierAlreadyExistsException;
import ec.com.erre.inventory.domain.SupplierNotFoundException;
import ec.com.erre.inventory.domain.port.ResultPage;
import ec.com.erre.inventory.domain.port.SupplierRepository;
import ec.com.erre.inventory.domain.port.SupplierSearch;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use cases of suppliers. Texts are stripped, and a blank optional text counts as missing.
 * Permissions are checked by the REST adapter.
 */
@Service
@Transactional(readOnly = true)
public class SupplierService {

    static final String IDENTIFICATION_TYPE = "identificationType";
    static final String IDENTIFICATION_NUMBER = "identificationNumber";

    private final SupplierRepository suppliers;

    public SupplierService(SupplierRepository suppliers) {
        this.suppliers = suppliers;
    }

    public ResultPage<Supplier> list(SupplierSearch search) {
        return suppliers.search(search);
    }

    public Supplier get(UUID id) {
        return suppliers.findById(id).orElseThrow(() -> new SupplierNotFoundException(id));
    }

    /** The identification must have the format of its type and not belong to another supplier. */
    @Transactional
    public Supplier create(NewSupplier newSupplier) {
        var identification =
                identification(
                        newSupplier.identificationType(), newSupplier.identificationNumber());
        if (suppliers.existsByIdentification(identification, null)) {
            throw new SupplierAlreadyExistsException(identification);
        }
        var contact =
                new Contact(
                        optional(newSupplier.contactName()),
                        optional(newSupplier.phone()),
                        optional(newSupplier.email()),
                        optional(newSupplier.address()));
        var creditDays = newSupplier.creditDays() == null ? 0 : newSupplier.creditDays();
        return suppliers.save(
                Supplier.create(
                        UUID.randomUUID(),
                        identification,
                        strip(newSupplier.legalName()),
                        optional(newSupplier.tradeName()),
                        contact,
                        creditDays,
                        optional(newSupplier.notes())));
    }

    /** Applies a merge patch. A new identification is checked like on creation. */
    @Transactional
    public Supplier update(UUID id, SupplierChanges changes) {
        var supplier = get(id);
        if (changes.isEmpty()) {
            return supplier;
        }
        if (changes.identificationType() != null || changes.identificationNumber() != null) {
            var identification =
                    identification(changes.identificationType(), changes.identificationNumber());
            if (!identification.equals(supplier.identification())) {
                if (suppliers.existsByIdentification(identification, id)) {
                    throw new SupplierAlreadyExistsException(identification);
                }
                supplier = supplier.withIdentification(identification);
            }
        }
        if (changes.legalName() != null) {
            supplier = supplier.withLegalName(strip(changes.legalName()));
        }
        supplier = supplier.withTradeName(apply(changes.tradeName(), supplier.tradeName()));
        var contact = supplier.contact();
        contact =
                new Contact(
                        apply(changes.contactName(), contact.name()),
                        apply(changes.phone(), contact.phone()),
                        apply(changes.email(), contact.email()),
                        apply(changes.address(), contact.address()));
        supplier = supplier.withContact(contact);
        if (changes.creditDays() != null) {
            supplier = supplier.withCreditDays(changes.creditDays());
        }
        supplier = supplier.withNotes(apply(changes.notes(), supplier.notes()));
        if (changes.active() != null) {
            supplier = supplier.withActive(changes.active());
        }
        return suppliers.save(supplier);
    }

    /** Both parts are required together; the number must have the format of the type. */
    private static Identification identification(IdentificationType type, String number) {
        if (type == null) {
            throw new InvalidFieldException(IDENTIFICATION_TYPE, Reason.REQUIRED);
        }
        if (number == null || number.isBlank()) {
            throw new InvalidFieldException(IDENTIFICATION_NUMBER, Reason.REQUIRED);
        }
        try {
            return new Identification(type, number.strip());
        } catch (IllegalArgumentException wrongFormat) {
            throw new InvalidFieldException(IDENTIFICATION_NUMBER, Reason.INVALID_FORMAT);
        }
    }

    private static String apply(Change<String> change, String current) {
        return optional(change.applyTo(current));
    }

    private static String strip(String text) {
        return text == null ? null : text.strip();
    }

    /** Stripped, or null when missing or blank. */
    private static String optional(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }
}
