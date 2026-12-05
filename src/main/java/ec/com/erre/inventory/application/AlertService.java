package ec.com.erre.inventory.application;

import ec.com.erre.inventory.application.Alert.Kind;
import ec.com.erre.inventory.domain.Purchase;
import ec.com.erre.inventory.domain.port.LotRepository;
import ec.com.erre.inventory.domain.port.Payable;
import ec.com.erre.inventory.domain.port.PurchaseRepository;
import ec.com.erre.inventory.domain.port.PurchaseSearch;
import ec.com.erre.inventory.domain.port.ResultPage;
import ec.com.erre.inventory.domain.port.StockEntry;
import ec.com.erre.inventory.domain.port.StockRepository;
import ec.com.erre.inventory.domain.port.StockSearch;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The alerts of the bell, from the most urgent: lots expired, purchases overdue, stock below its
 * minimum, lots about to expire and purchases about to be due. "Today" is the day in the time zone
 * of the business; "about to" is within the next days ({@code erre.alerts.days-ahead}, 7).
 */
@Service
@Transactional(readOnly = true)
public class AlertService {

    /** Names said in an alert; the rest is "and N more". */
    static final int NAMES = 3;

    /** Rows read to count and name what is about to happen. */
    private static final int WINDOW = 100;

    private final StockRepository stocks;
    private final LotRepository lots;
    private final PurchaseRepository purchases;
    private final Clock clock;
    private final ZoneId zone;
    private final int daysAhead;

    public AlertService(
            StockRepository stocks,
            LotRepository lots,
            PurchaseRepository purchases,
            Clock clock,
            ZoneId zone,
            @Value("${erre.alerts.days-ahead:7}") int daysAhead) {
        this.stocks = stocks;
        this.lots = lots;
        this.purchases = purchases;
        this.clock = clock;
        this.zone = zone;
        this.daysAhead = daysAhead;
    }

    /**
     * @param payments whether the user may see what is owed to the suppliers
     */
    public List<Alert> alerts(boolean payments) {
        var today = LocalDate.now(clock.withZone(zone));
        var alerts = new ArrayList<Alert>();

        var expired = lots.search(null, today.minusDays(1), 0, NAMES);
        add(alerts, Kind.LOT_EXPIRED, expired, lot -> lot.item().name(), null);

        if (payments) {
            var overdue =
                    purchases.search(
                            new PurchaseSearch(
                                    null, null, null, null, true, true, today, 0, NAMES));
            var owed =
                    purchases.payables(today).stream()
                            .map(Payable::overdue)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
            add(
                    alerts,
                    Kind.PURCHASE_OVERDUE,
                    overdue,
                    purchase -> purchase.supplier().legalName(),
                    owed);
        }

        var low = stocks.search(new StockSearch(null, null, true, true, 0, NAMES));
        if (low.totalElements() > 0) {
            alerts.add(
                    new Alert(
                            Kind.LOW_STOCK,
                            (int) low.totalElements(),
                            low.content().stream().map(StockEntry::name).toList(),
                            null,
                            0));
        }

        var soon = today.plusDays(daysAhead);
        var expiring =
                lots.search(null, soon, 0, WINDOW).content().stream()
                        .filter(lot -> !lot.info().expiryDate().isBefore(today))
                        .toList();
        if (!expiring.isEmpty()) {
            alerts.add(
                    new Alert(
                            Kind.LOT_EXPIRING,
                            expiring.size(),
                            names(expiring, lot -> lot.item().name()),
                            null,
                            daysAhead));
        }

        if (payments) {
            var due =
                    purchases
                            .search(
                                    new PurchaseSearch(
                                            null, null, null, null, true, null, today, soon, 0,
                                            WINDOW))
                            .content()
                            .stream()
                            .filter(purchase -> !purchase.dueDate().isBefore(today))
                            .toList();
            if (!due.isEmpty()) {
                alerts.add(
                        new Alert(
                                Kind.PURCHASE_DUE,
                                due.size(),
                                names(due, purchase -> purchase.supplier().legalName()),
                                due.stream()
                                        .map(Purchase::balance)
                                        .reduce(BigDecimal.ZERO, BigDecimal::add),
                                daysAhead));
            }
        }
        return alerts;
    }

    /** An alert of a page of what is overdue or expired, when there is any. */
    private static <T> void add(
            List<Alert> alerts,
            Kind kind,
            ResultPage<T> page,
            Function<T, String> name,
            BigDecimal amount) {
        if (page.totalElements() > 0) {
            alerts.add(
                    new Alert(
                            kind,
                            (int) page.totalElements(),
                            names(page.content(), name),
                            amount,
                            0));
        }
    }

    /** The first different names. */
    private static <T> List<String> names(List<T> rows, Function<T, String> name) {
        return rows.stream().map(name).distinct().limit(NAMES).toList();
    }
}
