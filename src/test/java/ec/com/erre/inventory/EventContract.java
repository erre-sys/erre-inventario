package ec.com.erre.inventory;

import static org.assertj.core.api.Assertions.assertThat;

import com.networknt.schema.InputFormat;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.dialect.Dialects;

/**
 * Checks that a published event matches its schema in the contract ({@code
 * asyncapi/inventory-events.yaml}), like {@link ApiContract} does for the API.
 */
final class EventContract {

    private static final String CONTRACT = "classpath:asyncapi/inventory-events.yaml";
    private static final SchemaRegistry SCHEMAS =
            SchemaRegistry.withDialect(Dialects.getOpenApi31());

    private EventContract() {}

    /**
     * The whole event (envelope and data) is valid against {@code #/components/schemas/<schema>}.
     */
    static void assertMatches(String schema, String event) {
        var errors =
                SCHEMAS.getSchema(SchemaLocation.of(CONTRACT + "#/components/schemas/" + schema))
                        .validate(event, InputFormat.JSON);
        assertThat(errors).as("Event against the contract schema %s: %s", schema, event).isEmpty();
    }
}
