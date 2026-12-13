package ec.com.erre.inventory.infrastructure.security;

import java.util.Map;
import java.util.Set;

/**
 * Permissions checked by the API, and the realm roles (Keycloak, realm erre) that grant them. The
 * mapping lives in the service, so changing what a role can do is a reviewed code change.
 */
public final class Permissions {

    public static final String UNITS_READ = "units:read";
    public static final String UNITS_CREATE = "units:create";
    public static final String UNITS_EDIT = "units:edit";
    public static final String ITEMS_READ = "items:read";
    public static final String ITEMS_CREATE = "items:create";
    public static final String ITEMS_EDIT = "items:edit";
    public static final String SUPPLIERS_READ = "suppliers:read";
    public static final String SUPPLIERS_CREATE = "suppliers:create";
    public static final String SUPPLIERS_EDIT = "suppliers:edit";
    public static final String PURCHASES_READ = "purchases:read";
    public static final String PURCHASES_CREATE = "purchases:create";
    public static final String PURCHASES_CONFIRM = "purchases:confirm";
    public static final String PURCHASES_VOID = "purchases:void";
    public static final String STOCK_READ = "stock:read";
    public static final String STOCK_OUTPUT = "stock:output";
    public static final String STOCK_ADJUST = "stock:adjust";
    public static final String PAYMENTS_READ = "payments:read";
    public static final String PAYMENTS_CREATE = "payments:create";
    public static final String PAYMENTS_VOID = "payments:void";
    public static final String PRODUCTIONS_CREATE = "productions:create";

    /** Publish again the state of every item, for the initial load of other services. */
    public static final String EVENTS_REPLAY = "events:replay";

    private static final Map<String, Set<String>> BY_ROLE =
            Map.of(
                    "ADMIN",
                            Set.of(
                                    UNITS_READ,
                                    UNITS_CREATE,
                                    UNITS_EDIT,
                                    ITEMS_READ,
                                    ITEMS_CREATE,
                                    ITEMS_EDIT,
                                    SUPPLIERS_READ,
                                    SUPPLIERS_CREATE,
                                    SUPPLIERS_EDIT,
                                    PURCHASES_READ,
                                    PURCHASES_CREATE,
                                    PURCHASES_CONFIRM,
                                    PURCHASES_VOID,
                                    STOCK_READ,
                                    STOCK_OUTPUT,
                                    STOCK_ADJUST,
                                    PAYMENTS_READ,
                                    PAYMENTS_CREATE,
                                    PAYMENTS_VOID,
                                    PRODUCTIONS_CREATE,
                                    EVENTS_REPLAY),
                    "CAJERO",
                            Set.of(
                                    UNITS_READ,
                                    ITEMS_READ,
                                    SUPPLIERS_READ,
                                    PURCHASES_READ,
                                    STOCK_READ,
                                    STOCK_OUTPUT,
                                    PAYMENTS_READ),
                    "VENDEDOR", Set.of(UNITS_READ, ITEMS_READ, STOCK_READ));

    private Permissions() {}

    /** Permissions granted by a realm role; none for an unknown role. Role names are exact. */
    public static Set<String> grantedBy(String role) {
        return BY_ROLE.getOrDefault(role, Set.of());
    }
}
