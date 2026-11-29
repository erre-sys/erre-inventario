package ec.com.erre.inventory.infrastructure.in.rest;

import ec.com.erre.inventory.application.MovementService;
import ec.com.erre.inventory.domain.port.Searches;
import ec.com.erre.inventory.infrastructure.security.Permissions;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Movements by hand: exits ({@code /stock-outputs}), adjustments to a count ({@code
 * /stock-adjustments}) and batches ({@code /productions}). Each operation checks its permission.
 */
@RestController
public class MovementController {

    private static final String CAN_READ = "hasAuthority('" + Permissions.STOCK_READ + "')";
    private static final String CAN_OUTPUT = "hasAuthority('" + Permissions.STOCK_OUTPUT + "')";
    private static final String CAN_ADJUST = "hasAuthority('" + Permissions.STOCK_ADJUST + "')";
    private static final String CAN_PRODUCE =
            "hasAuthority('" + Permissions.PRODUCTIONS_CREATE + "')";

    private final MovementService movements;

    public MovementController(MovementService movements) {
        this.movements = movements;
    }

    @PostMapping("/stock-outputs")
    @PreAuthorize(CAN_OUTPUT)
    public ResponseEntity<MovementResponse> output(@Valid @RequestBody OutputRequest request) {
        var movement =
                movements.output(
                        request.itemId(),
                        request.reason(),
                        request.amount(),
                        request.unit(),
                        request.note());
        return ResponseEntity.status(HttpStatus.CREATED).body(MovementResponse.from(movement));
    }

    @PostMapping("/stock-adjustments")
    @PreAuthorize(CAN_ADJUST)
    public ResponseEntity<MovementResponse> adjust(@Valid @RequestBody AdjustmentRequest request) {
        var movement =
                movements.adjust(
                        request.itemId(), request.counted(), request.unit(), request.note());
        return ResponseEntity.status(HttpStatus.CREATED).body(MovementResponse.from(movement));
    }

    @GetMapping("/productions")
    @PreAuthorize(CAN_READ)
    public PageResponse<ProductionResponse> productions(
            @RequestParam(name = "page", defaultValue = "0")
                    @Min(value = 0, message = "{page.invalid}")
                    int page,
            @RequestParam(name = "size", defaultValue = "" + Searches.DEFAULT_SIZE)
                    @Min(value = 1, message = "{size.invalid}")
                    @Max(value = Searches.MAX_SIZE, message = "{size.invalid}")
                    int size,
            @RequestParam(name = "item", required = false) UUID item) {
        return PageResponse.of(movements.productions(item, page, size), ProductionResponse::from);
    }

    @GetMapping("/productions/{id}")
    @PreAuthorize(CAN_READ)
    public ProductionResponse production(@PathVariable("id") UUID id) {
        return ProductionResponse.from(movements.production(id));
    }

    @PostMapping("/productions")
    @PreAuthorize(CAN_PRODUCE)
    public ResponseEntity<ProductionResponse> produce(
            @Valid @RequestBody ProductionRequest request) {
        var production = movements.produce(request.toNewProduction());
        var location =
                ServletUriComponentsBuilder.fromCurrentRequest()
                        .path("/{id}")
                        .buildAndExpand(production.id())
                        .toUri();
        return ResponseEntity.created(location).body(ProductionResponse.from(production));
    }
}
