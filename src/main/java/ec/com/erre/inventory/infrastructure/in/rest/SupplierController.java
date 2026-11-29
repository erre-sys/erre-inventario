package ec.com.erre.inventory.infrastructure.in.rest;

import ec.com.erre.inventory.application.SupplierService;
import ec.com.erre.inventory.domain.port.Searches;
import ec.com.erre.inventory.domain.port.SupplierSearch;
import ec.com.erre.inventory.domain.port.SupplierSort;
import ec.com.erre.inventory.infrastructure.security.Permissions;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Suppliers: {@code /suppliers}. Each operation checks its permission. */
@RestController
@RequestMapping("/suppliers")
public class SupplierController {

    private static final String CAN_READ = "hasAuthority('" + Permissions.SUPPLIERS_READ + "')";
    private static final String CAN_CREATE = "hasAuthority('" + Permissions.SUPPLIERS_CREATE + "')";
    private static final String CAN_EDIT = "hasAuthority('" + Permissions.SUPPLIERS_EDIT + "')";

    private final SupplierService suppliers;

    public SupplierController(SupplierService suppliers) {
        this.suppliers = suppliers;
    }

    @GetMapping
    @PreAuthorize(CAN_READ)
    public PageResponse<SupplierResponse> list(
            @RequestParam(name = "page", defaultValue = "0")
                    @Min(value = 0, message = "{page.invalid}")
                    int page,
            @RequestParam(name = "size", defaultValue = "" + Searches.DEFAULT_SIZE)
                    @Min(value = 1, message = "{size.invalid}")
                    @Max(value = Searches.MAX_SIZE, message = "{size.invalid}")
                    int size,
            @RequestParam(name = "sort", defaultValue = "legalName,asc")
                    @Pattern(
                            regexp = ApiPatterns.SUPPLIER_SORT,
                            message = "{supplier.sort.invalid}")
                    String sort,
            @RequestParam(name = "text", required = false)
                    @Size(min = 1, max = 80, message = "{supplier.text.invalid}")
                    String text,
            @RequestParam(name = "active", required = false) Boolean active) {
        var order = SortParam.parse(sort);
        var field =
                "tradeName".equals(order.field())
                        ? SupplierSort.TRADE_NAME
                        : SupplierSort.LEGAL_NAME;
        var search = new SupplierSearch(text, active, page, size, field, order.ascending());
        return PageResponse.of(suppliers.list(search), SupplierResponse::from);
    }

    @GetMapping("/{id}")
    @PreAuthorize(CAN_READ)
    public SupplierResponse get(@PathVariable("id") UUID id) {
        return SupplierResponse.from(suppliers.get(id));
    }

    @PostMapping
    @PreAuthorize(CAN_CREATE)
    public ResponseEntity<SupplierResponse> create(
            @Valid @RequestBody SupplierCreateRequest request) {
        var created = suppliers.create(request.toNewSupplier());
        var location =
                ServletUriComponentsBuilder.fromCurrentRequest()
                        .path("/{id}")
                        .buildAndExpand(created.id())
                        .toUri();
        return ResponseEntity.created(location).body(SupplierResponse.from(created));
    }

    @PatchMapping(path = "/{id}", consumes = UnitController.MERGE_PATCH_JSON)
    @PreAuthorize(CAN_EDIT)
    public SupplierResponse update(
            @PathVariable("id") UUID id, @Valid @RequestBody SupplierPatchRequest request) {
        if (request.isEmpty()) {
            throw new EmptyPatchException();
        }
        return SupplierResponse.from(suppliers.update(id, request.toChanges()));
    }
}
