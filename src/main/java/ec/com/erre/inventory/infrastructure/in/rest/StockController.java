package ec.com.erre.inventory.infrastructure.in.rest;

import ec.com.erre.inventory.application.StockService;
import ec.com.erre.inventory.domain.port.Searches;
import ec.com.erre.inventory.domain.port.StockSearch;
import ec.com.erre.inventory.infrastructure.security.Permissions;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Stock of the items ({@code /stock}) and the kardex of each ({@code /items/{id}/movements}). */
@RestController
public class StockController {

    private static final String CAN_READ = "hasAuthority('" + Permissions.STOCK_READ + "')";

    private final StockService stock;

    public StockController(StockService stock) {
        this.stock = stock;
    }

    @GetMapping("/stock")
    @PreAuthorize(CAN_READ)
    public PageResponse<StockEntryResponse> list(
            @RequestParam(name = "page", defaultValue = "0")
                    @Min(value = 0, message = "{page.invalid}")
                    int page,
            @RequestParam(name = "size", defaultValue = "" + Searches.DEFAULT_SIZE)
                    @Min(value = 1, message = "{size.invalid}")
                    @Max(value = Searches.MAX_SIZE, message = "{size.invalid}")
                    int size,
            @RequestParam(name = "text", required = false)
                    @Size(min = 1, max = ApiPatterns.ITEM_NAME_MAX, message = "{item.text.invalid}")
                    String text,
            @RequestParam(name = "category", required = false) UUID category,
            @RequestParam(name = "low", required = false) Boolean low,
            @RequestParam(name = "active", required = false) Boolean active) {
        var search = new StockSearch(text, category, low, active, page, size);
        return PageResponse.of(stock.list(search), StockEntryResponse::from);
    }

    @GetMapping("/items/{id}/movements")
    @PreAuthorize(CAN_READ)
    public PageResponse<MovementResponse> movements(
            @PathVariable("id") UUID id,
            @RequestParam(name = "page", defaultValue = "0")
                    @Min(value = 0, message = "{page.invalid}")
                    int page,
            @RequestParam(name = "size", defaultValue = "" + Searches.DEFAULT_SIZE)
                    @Min(value = 1, message = "{size.invalid}")
                    @Max(value = Searches.MAX_SIZE, message = "{size.invalid}")
                    int size,
            @RequestParam(name = "from", required = false) LocalDate from,
            @RequestParam(name = "to", required = false) LocalDate to) {
        return PageResponse.of(stock.movements(id, from, to, page, size), MovementResponse::from);
    }
}
