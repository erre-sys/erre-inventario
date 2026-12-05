package ec.com.erre.inventory.infrastructure.in.rest;

import ec.com.erre.inventory.application.LotService;
import ec.com.erre.inventory.domain.port.Searches;
import ec.com.erre.inventory.infrastructure.security.Permissions;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Lots with stock left: {@code /lots}. */
@RestController
public class LotController {

    private static final String CAN_READ = "hasAuthority('" + Permissions.STOCK_READ + "')";

    private final LotService lots;

    public LotController(LotService lots) {
        this.lots = lots;
    }

    @GetMapping("/lots")
    @PreAuthorize(CAN_READ)
    public PageResponse<LotResponse> list(
            @RequestParam(name = "page", defaultValue = "0")
                    @Min(value = 0, message = "{page.invalid}")
                    int page,
            @RequestParam(name = "size", defaultValue = "" + Searches.DEFAULT_SIZE)
                    @Min(value = 1, message = "{size.invalid}")
                    @Max(value = Searches.MAX_SIZE, message = "{size.invalid}")
                    int size,
            @RequestParam(name = "item", required = false) UUID item,
            @RequestParam(name = "expiringBy", required = false) LocalDate expiringBy) {
        return PageResponse.of(lots.list(item, expiringBy, page, size), LotResponse::from);
    }
}
