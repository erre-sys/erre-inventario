package ec.com.erre.inventory.application;

import ec.com.erre.inventory.application.InvalidFieldException.Reason;
import ec.com.erre.inventory.domain.Purchase;
import ec.com.erre.inventory.domain.PurchaseStatus;
import ec.com.erre.inventory.domain.SupplierPayment;
import ec.com.erre.inventory.domain.SupplierPayment.Allocation;
import ec.com.erre.inventory.domain.SupplierPaymentNotFoundException;
import ec.com.erre.inventory.domain.port.Payable;
import ec.com.erre.inventory.domain.port.PurchaseRepository;
import ec.com.erre.inventory.domain.port.ResultPage;
import ec.com.erre.inventory.domain.port.Searches;
import ec.com.erre.inventory.domain.port.SupplierPaymentRepository;
import ec.com.erre.inventory.domain.port.SupplierRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import org.springframework.data.domain.AuditorAware;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use cases of the payments to suppliers: what is owed, registering a payment and voiding it. A
 * payment changes what is paid of its purchases in the same transaction, with the purchases locked
 * in the order of their ids, so two payments never pay the same balance twice.
 */
@Service
@Transactional(readOnly = true)
public class SupplierPaymentService {

    private static final String SUPPLIER = "supplierId";

    private final SupplierPaymentRepository payments;
    private final PurchaseRepository purchases;
    private final SupplierRepository suppliers;
    private final AuditorAware<String> auditor;
    private final Clock clock;
    private final ZoneId zone;

    public SupplierPaymentService(
            SupplierPaymentRepository payments,
            PurchaseRepository purchases,
            SupplierRepository suppliers,
            AuditorAware<String> auditor,
            Clock clock,
            ZoneId zone) {
        this.payments = payments;
        this.purchases = purchases;
        this.suppliers = suppliers;
        this.auditor = auditor;
        this.clock = clock;
        this.zone = zone;
    }

    /**
     * @param purchaseId only the payments that paid this purchase; null for all
     * @param active true for the active payments, false for the voided ones, null for all
     */
    public ResultPage<SupplierPayment> list(
            UUID supplierId,
            UUID purchaseId,
            Boolean active,
            LocalDate from,
            LocalDate to,
            int page,
            int size) {
        Searches.checkPage(page, size);
        return payments.search(supplierId, purchaseId, active, from, to, page, size);
    }

    public SupplierPayment get(UUID id) {
        return payments.findById(id).orElseThrow(() -> new SupplierPaymentNotFoundException(id));
    }

    /** What is owed to each supplier, by the nearest due date. */
    public List<Payable> payables() {
        return purchases.payables(today());
    }

    /**
     * Registers a payment. Every purchase must be a confirmed one of the supplier, and each amount
     * at most what is still owed of it.
     */
    @Transactional
    public SupplierPayment register(NewSupplierPayment data) {
        var supplier =
                suppliers
                        .findById(data.supplierId())
                        .orElseThrow(() -> new InvalidFieldException(SUPPLIER, Reason.NOT_FOUND));
        if (data.date().isAfter(today())) {
            throw new InvalidFieldException("date", Reason.NOT_APPLICABLE);
        }
        var seen = new HashSet<UUID>();
        for (int index = 0; index < data.allocations().size(); index++) {
            if (!seen.add(data.allocations().get(index).purchaseId())) {
                throw new InvalidFieldException(field(index, "purchaseId"), Reason.DUPLICATE);
            }
        }
        var locked = locked(seen);
        var allocations = new ArrayList<Allocation>();
        for (int index = 0; index < data.allocations().size(); index++) {
            var wanted = data.allocations().get(index);
            var purchase = locked.get(wanted.purchaseId());
            if (purchase == null) {
                throw new InvalidFieldException(field(index, "purchaseId"), Reason.NOT_FOUND);
            }
            if (purchase.status() != PurchaseStatus.CONFIRMED
                    || !purchase.supplier().id().equals(supplier.id())) {
                throw new InvalidFieldException(field(index, "purchaseId"), Reason.NOT_APPLICABLE);
            }
            if (wanted.amount().compareTo(purchase.balance()) > 0) {
                throw new InvalidFieldException(field(index, "amount"), Reason.EXCEEDS_BALANCE);
            }
            purchases.save(purchase.pay(wanted.amount()));
            allocations.add(
                    new Allocation(
                            purchase.id(),
                            purchase.number(),
                            purchase.invoiceNumber(),
                            wanted.amount()));
        }
        var payment =
                new SupplierPayment(
                        UUID.randomUUID(),
                        0,
                        new Purchase.SupplierRef(supplier.id(), supplier.legalName()),
                        data.date(),
                        data.method(),
                        optional(data.reference()),
                        optional(data.notes()),
                        allocations,
                        null,
                        null);
        return payments.save(payment);
    }

    /** Voids a payment: what it paid of each purchase is owed again. */
    @Transactional
    public SupplierPayment voidIt(UUID id, String reason) {
        var payment = get(id);
        var voided =
                payment.voidIt(user(), Instant.now(clock), reason == null ? null : reason.strip());
        var ids = new HashSet<UUID>();
        payment.allocations().forEach(allocation -> ids.add(allocation.purchaseId()));
        var locked = locked(ids);
        for (var allocation : payment.allocations()) {
            purchases.save(locked.get(allocation.purchaseId()).unpay(allocation.amount()));
        }
        return payments.save(voided);
    }

    /** The purchases that exist, locked in the order of their ids. */
    private Map<UUID, Purchase> locked(Set<UUID> ids) {
        var locked = new TreeMap<UUID, Purchase>();
        new TreeSet<>(ids)
                .forEach(id -> purchases.lock(id).ifPresent(found -> locked.put(id, found)));
        return locked;
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(zone));
    }

    /**
     * The name of a field of an allocation, as the API reports it: {@code allocations[0].amount}.
     */
    static String field(int index, String name) {
        return "allocations[" + index + "]." + name;
    }

    private String user() {
        return auditor.getCurrentAuditor().orElse("system");
    }

    private static String optional(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }
}
