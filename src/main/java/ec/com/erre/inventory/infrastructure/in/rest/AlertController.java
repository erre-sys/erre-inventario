package ec.com.erre.inventory.infrastructure.in.rest;

import ec.com.erre.inventory.application.Alert;
import ec.com.erre.inventory.application.AlertService;
import ec.com.erre.inventory.infrastructure.security.Permissions;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The alerts of the bell: {@code /alerts}. What is owed to the suppliers is only for who may see
 * the payments. The texts are in {@code messages.properties}.
 */
@RestController
public class AlertController {

    private static final String CAN_READ = "hasAuthority('" + Permissions.STOCK_READ + "')";
    private static final Locale SPANISH = Locale.of("es");

    private final AlertService alerts;
    private final MessageSource messages;

    public AlertController(AlertService alerts, MessageSource messages) {
        this.alerts = alerts;
        this.messages = messages;
    }

    @GetMapping("/alerts")
    @PreAuthorize(CAN_READ)
    public List<AlertResponse> list(Authentication user) {
        var payments =
                user.getAuthorities().stream()
                        .anyMatch(granted ->
                                Permissions.PAYMENTS_READ.equals(granted.getAuthority()));
        return alerts.alerts(payments).stream().map(this::response).toList();
    }

    private AlertResponse response(Alert alert) {
        var key = "alert." + alert.kind();
        var names = String.join(", ", alert.names());
        if (alert.count() > alert.names().size()) {
            names += messages.getMessage("alert.more", null, SPANISH);
        }
        var amount =
                alert.amount() == null
                        ? ""
                        : alert.amount().setScale(2, RoundingMode.HALF_UP).toPlainString();
        return new AlertResponse(
                alert.kind(),
                alert.kind().severity(),
                alert.count(),
                messages.getMessage(key + ".title", null, SPANISH),
                messages.getMessage(
                        key + ".detail",
                        new Object[] {alert.count(), names, amount, alert.days()},
                        SPANISH));
    }

    /** Contract: {@code Alert}. */
    record AlertResponse(
            Alert.Kind kind, Alert.Severity severity, int count, String title, String detail) {}
}
