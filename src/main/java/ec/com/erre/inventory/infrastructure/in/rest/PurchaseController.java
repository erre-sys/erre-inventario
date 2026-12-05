package ec.com.erre.inventory.infrastructure.in.rest;

import ec.com.erre.inventory.application.PurchaseService;
import ec.com.erre.inventory.domain.PurchaseStatus;
import ec.com.erre.inventory.domain.port.PurchaseSearch;
import ec.com.erre.inventory.domain.port.Searches;
import ec.com.erre.inventory.infrastructure.security.Permissions;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Purchases: {@code /purchases}. Each operation checks its permission. */
@RestController
@RequestMapping("/purchases")
public class PurchaseController {

    private static final String CAN_READ = "hasAuthority('" + Permissions.PURCHASES_READ + "')";
    private static final String CAN_CREATE = "hasAuthority('" + Permissions.PURCHASES_CREATE + "')";
    private static final String CAN_CONFIRM =
            "hasAuthority('" + Permissions.PURCHASES_CONFIRM + "')";
    private static final String CAN_VOID = "hasAuthority('" + Permissions.PURCHASES_VOID + "')";

    private final PurchaseService purchases;
    private final Clock clock;
    private final ZoneId zone;

    public PurchaseController(PurchaseService purchases, Clock clock, ZoneId zone) {
        this.purchases = purchases;
        this.clock = clock;
        this.zone = zone;
    }

    @GetMapping
    @PreAuthorize(CAN_READ)
    public PageResponse<PurchaseSummaryResponse> list(
            @RequestParam(name = "page", defaultValue = "0")
                    @Min(value = 0, message = "{page.invalid}")
                    int page,
            @RequestParam(name = "size", defaultValue = "" + Searches.DEFAULT_SIZE)
                    @Min(value = 1, message = "{size.invalid}")
                    @Max(value = Searches.MAX_SIZE, message = "{size.invalid}")
                    int size,
            @RequestParam(name = "status", required = false) PurchaseStatus status,
            @RequestParam(name = "supplier", required = false) UUID supplier,
            @RequestParam(name = "from", required = false) LocalDate from,
            @RequestParam(name = "to", required = false) LocalDate to,
            @RequestParam(name = "payable", required = false) Boolean payable,
            @RequestParam(name = "overdue", required = false) Boolean overdue) {
        var today = LocalDate.now(clock.withZone(zone));
        var search =
                new PurchaseSearch(status, supplier, from, to, payable, overdue, today, page, size);
        return PageResponse.of(purchases.list(search), PurchaseSummaryResponse::from);
    }

    @GetMapping("/{id}")
    @PreAuthorize(CAN_READ)
    public PurchaseResponse get(@PathVariable("id") UUID id) {
        return PurchaseResponse.from(purchases.get(id));
    }

    @PostMapping
    @PreAuthorize(CAN_CREATE)
    public ResponseEntity<PurchaseResponse> create(@Valid @RequestBody PurchaseRequest request) {
        var created = purchases.create(request.toNewPurchase());
        var location =
                ServletUriComponentsBuilder.fromCurrentRequest()
                        .path("/{id}")
                        .buildAndExpand(created.id())
                        .toUri();
        return ResponseEntity.created(location).body(PurchaseResponse.from(created));
    }

    @PutMapping("/{id}")
    @PreAuthorize(CAN_CREATE)
    public PurchaseResponse replace(
            @PathVariable("id") UUID id, @Valid @RequestBody PurchaseRequest request) {
        return PurchaseResponse.from(purchases.replace(id, request.toNewPurchase()));
    }

    @PostMapping("/{id}/confirm")
    @PreAuthorize(CAN_CONFIRM)
    public PurchaseResponse confirm(@PathVariable("id") UUID id) {
        return PurchaseResponse.from(purchases.confirm(id));
    }

    @PostMapping("/{id}/void")
    @PreAuthorize(CAN_VOID)
    public PurchaseResponse voidIt(
            @PathVariable("id") UUID id, @Valid @RequestBody VoidRequest request) {
        return PurchaseResponse.from(purchases.voidIt(id, request.reason()));
    }
}
