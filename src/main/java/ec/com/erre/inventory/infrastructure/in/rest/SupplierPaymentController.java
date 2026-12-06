package ec.com.erre.inventory.infrastructure.in.rest;

import ec.com.erre.inventory.application.SupplierPaymentService;
import ec.com.erre.inventory.domain.port.Searches;
import ec.com.erre.inventory.infrastructure.security.Permissions;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Payments to suppliers ({@code /supplier-payments}) and what is owed ({@code /payables}). */
@RestController
public class SupplierPaymentController {

    private static final String CAN_READ = "hasAuthority('" + Permissions.PAYMENTS_READ + "')";
    private static final String CAN_CREATE = "hasAuthority('" + Permissions.PAYMENTS_CREATE + "')";
    private static final String CAN_VOID = "hasAuthority('" + Permissions.PAYMENTS_VOID + "')";

    private final SupplierPaymentService payments;

    public SupplierPaymentController(SupplierPaymentService payments) {
        this.payments = payments;
    }

    @GetMapping("/supplier-payments")
    @PreAuthorize(CAN_READ)
    public PageResponse<SupplierPaymentResponse> list(
            @RequestParam(name = "page", defaultValue = "0")
                    @Min(value = 0, message = "{page.invalid}")
                    int page,
            @RequestParam(name = "size", defaultValue = "" + Searches.DEFAULT_SIZE)
                    @Min(value = 1, message = "{size.invalid}")
                    @Max(value = Searches.MAX_SIZE, message = "{size.invalid}")
                    int size,
            @RequestParam(name = "supplier", required = false) UUID supplier,
            @RequestParam(name = "purchase", required = false) UUID purchase,
            @RequestParam(name = "status", required = false) SupplierPaymentResponse.Status status,
            @RequestParam(name = "from", required = false) LocalDate from,
            @RequestParam(name = "to", required = false) LocalDate to) {
        var active = status == null ? null : status == SupplierPaymentResponse.Status.ACTIVE;
        return PageResponse.of(
                payments.list(supplier, purchase, active, from, to, page, size),
                SupplierPaymentResponse::from);
    }

    @GetMapping("/supplier-payments/{id}")
    @PreAuthorize(CAN_READ)
    public SupplierPaymentResponse get(@PathVariable("id") UUID id) {
        return SupplierPaymentResponse.from(payments.get(id));
    }

    @PostMapping("/supplier-payments")
    @PreAuthorize(CAN_CREATE)
    public ResponseEntity<SupplierPaymentResponse> register(
            @Valid @RequestBody SupplierPaymentRequest request) {
        var created = payments.register(request.toNewPayment());
        var location =
                ServletUriComponentsBuilder.fromCurrentRequest()
                        .path("/{id}")
                        .buildAndExpand(created.id())
                        .toUri();
        return ResponseEntity.created(location).body(SupplierPaymentResponse.from(created));
    }

    @PostMapping("/supplier-payments/{id}/void")
    @PreAuthorize(CAN_VOID)
    public SupplierPaymentResponse voidIt(
            @PathVariable("id") UUID id, @Valid @RequestBody VoidRequest request) {
        return SupplierPaymentResponse.from(payments.voidIt(id, request.reason()));
    }

    @GetMapping("/payables")
    @PreAuthorize(CAN_READ)
    public List<PayableResponse> payables() {
        return payments.payables().stream().map(PayableResponse::from).toList();
    }
}
