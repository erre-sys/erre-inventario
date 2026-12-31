package ec.com.erre.inventory;

import static ec.com.erre.inventory.ApiTokens.admin;
import static ec.com.erre.inventory.EventsTestConfiguration.PROBE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import ec.com.erre.inventory.application.RecipeProductionHandler;
import ec.com.erre.inventory.infrastructure.messaging.EventEnvelope;
import ec.com.erre.inventory.infrastructure.messaging.EventMapper;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;

/**
 * Inventory and its events end to end, with a real PostgreSQL and RabbitMQ (ADR 0031): what it
 * publishes matches its contract, and a batch of erre-recetas is produced once or rejected with
 * nothing applied. Not transactional: the outbox and the queue work in other threads, so each test
 * uses its own names.
 */
@Import(EventsTestConfiguration.class)
@SpringBootTest(
        properties = {
            "erre.events.enabled=true",
            "erre.events.queue=" + EventsTestConfiguration.QUEUE,
            "erre.events.retry-backoff=50ms,50ms,50ms",
            "erre.events.relay-interval-ms=100"
        })
class InventoryEventsTest {

    private static final long RECEIVE_TIMEOUT_MILLIS = 15_000;

    @Autowired WebApplicationContext context;
    @Autowired RabbitTemplate rabbit;
    @Autowired EventMapper mapper;
    @Autowired JdbcClient jdbc;

    private MockMvc mvc;
    private String flour;
    private String dough;

    @BeforeEach
    void setUp() throws Exception {
        mvc =
                MockMvcBuilders.webAppContextSetup(context)
                        .apply(SecurityMockMvcConfigurers.springSecurity())
                        .build();
        var suffix = UUID.randomUUID().toString().substring(0, 8);
        var bakery = idOf(post("/item-categories", "{\"name\": \"Panadería " + suffix + "\"}"));
        flour = item("Harina " + suffix, "PURCHASED", bakery);
        dough = item("Masa " + suffix, "PREPARED", bakery);
        post(
                        "/stock-adjustments",
                        "{\"itemId\": \"%s\", \"countedQuantity\": \"5\", \"unit\": \"kg\", \"note\": \"Conteo\"}"
                                .formatted(flour))
                .andExpect(status().isCreated());
    }

    // --- What inventory publishes -------------------------------------------------------------

    @Test
    void creatingAnItemTellsItsWholeStateAsTheContractSays() {
        var event = nextEvent("inventory.item.changed", data -> flour.equals(text(data, "itemId")));

        EventContract.assertMatches("ItemChangedEvent", event);
        assertThat(JsonPath.<String>read(event, "$.data.kind")).isEqualTo("PURCHASED");
        assertThat(JsonPath.<String>read(event, "$.data.stockUnit")).isEqualTo("g");
        assertThat(JsonPath.<Boolean>read(event, "$.data.active")).isTrue();
    }

    @Test
    void theInitialLoadPublishesEveryItemAgain() throws Exception {
        post("/event-replays", "")
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.units").isNumber())
                .andExpect(jsonPath("$.items").isNumber())
                .andExpect(ApiContract.matches("EventReplay"));

        // In the order inventory publishes them: the item when it was created, then the load,
        // which sends the units first, then the items and then their costs
        nextEvent("inventory.item.changed", data -> dough.equals(text(data, "itemId")));
        var gram = nextEvent("inventory.unit.changed", data -> "g".equals(text(data, "code")));
        EventContract.assertMatches("UnitChangedEvent", gram);
        var again = nextEvent("inventory.item.changed", data -> dough.equals(text(data, "itemId")));
        EventContract.assertMatches("ItemChangedEvent", again);
        var cost =
                nextEvent(
                        "inventory.item-cost.changed", data -> dough.equals(text(data, "itemId")));
        EventContract.assertMatches("ItemCostChangedEvent", cost);
    }

    // --- Batches of erre-recetas --------------------------------------------------------------

    @Test
    void aBatchOfRecipesIsProducedAndAnswered() {
        var batch = UUID.randomUUID();

        send(registered(batch, "1"));
        var applied = answerTo(batch);

        EventContract.assertMatches("ProductionAppliedEvent", applied);
        assertThat(JsonPath.<String>read(applied, "$.type"))
                .isEqualTo("inventory.production.applied");
        assertThat(JsonPath.<String>read(applied, "$.data.quantity")).isEqualTo("1000.000");
        assertThat(stockOf(flour)).isEqualByComparingTo("4000");
        assertThat(stockOf(dough)).isEqualByComparingTo("1000");
    }

    @Test
    void aBatchTellsTheNewStockOfWhatItProducedInItsBaseUnit() {
        var batch = UUID.randomUUID();

        // Before the answer: the stock is told in the same transaction, first
        send(registered(batch, "1"));

        var stock =
                nextEvent("inventory.stock.changed", data -> dough.equals(text(data, "itemId")));
        EventContract.assertMatches("StockChangedEvent", stock);
        assertThat(new BigDecimal(JsonPath.<String>read(stock, "$.data.quantity")))
                .isEqualByComparingTo(stockOf(dough));
        assertThat(JsonPath.<String>read(stock, "$.data.unit")).isEqualTo("g");
    }

    @Test
    void theSameBatchInTwoEventsIsProducedOnlyOnce() {
        var batch = UUID.randomUUID();

        // Two different events (erre-recetas published it twice) for the same batch
        send(registered(batch, "1"));
        send(registered(batch, "1"));
        var first = answerTo(batch);
        var second = answerTo(batch);

        assertThat(JsonPath.<String>read(second, "$.data.productionId"))
                .isEqualTo(JsonPath.<String>read(first, "$.data.productionId"));
        assertThat(stockOf(flour)).isEqualByComparingTo("4000");
        assertThat(
                        jdbc.sql("SELECT count(*) FROM production WHERE item_id = :item")
                                .param("item", UUID.fromString(dough))
                                .query(Long.class)
                                .single())
                .isEqualTo(1);
    }

    @Test
    void aBatchWithoutEnoughStockIsRejectedWithNothingApplied() {
        var batch = UUID.randomUUID();

        send(registered(batch, "6"));
        var rejected = answerTo(batch);

        EventContract.assertMatches("ProductionRejectedEvent", rejected);
        assertThat(JsonPath.<String>read(rejected, "$.type"))
                .isEqualTo("inventory.production.rejected");
        assertThat(JsonPath.<String>read(rejected, "$.data.code")).isEqualTo("INSUFFICIENT_STOCK");
        assertThat(JsonPath.<String>read(rejected, "$.data.available")).isEqualTo("5000.000");
        assertThat(JsonPath.<String>read(rejected, "$.data.requested")).isEqualTo("6000.000");
        assertThat(stockOf(flour)).isEqualByComparingTo("5000");
        assertThat(stockOf(dough)).isEqualByComparingTo("0");
    }

    // --- Helpers -------------------------------------------------------------------------------

    private EventEnvelope registered(UUID batch, String flourKilos) {
        var data =
                new RecipeProductionHandler.ProductionRegistered(
                        batch,
                        UUID.fromString(dough),
                        "1",
                        "kg",
                        null,
                        null,
                        null,
                        List.of(
                                new RecipeProductionHandler.ProductionRegistered.Used(
                                        UUID.fromString(flour), flourKilos, "kg")));
        return new EventEnvelope(
                UUID.randomUUID(),
                RecipeProductionHandler.TYPE,
                1,
                Instant.now(),
                "erre-dev",
                mapper.json().valueToTree(data));
    }

    private void send(EventEnvelope event) {
        EventContract.assertMatches(
                "ProductionRegisteredEvent", mapper.json().writeValueAsString(event));
        rabbit.send(
                "erre.eventos",
                event.type(),
                MessageBuilder.withBody(mapper.json().writeValueAsBytes(event))
                        .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                        .setMessageId(event.id().toString())
                        .build());
    }

    /** The answer of inventory to a batch: applied or rejected. */
    private String answerTo(UUID batch) {
        return nextEvent(
                type -> type.startsWith("inventory.production."),
                data -> batch.toString().equals(text(data, "batchId")));
    }

    private String nextEvent(String type, Predicate<JsonNode> data) {
        return nextEvent(type::equals, data);
    }

    /**
     * The next event in the probe that matches; the others (from other tests) are skipped. Fails
     * after the timeout.
     */
    private String nextEvent(Predicate<String> type, Predicate<JsonNode> data) {
        var deadline = System.currentTimeMillis() + RECEIVE_TIMEOUT_MILLIS;
        while (System.currentTimeMillis() < deadline) {
            var message = rabbit.receive(PROBE, 500);
            if (message == null) {
                continue;
            }
            var body = new String(message.getBody(), StandardCharsets.UTF_8);
            var event = mapper.json().readTree(body);
            if (type.test(event.get("type").asString()) && data.test(event.get("data"))) {
                return body;
            }
        }
        throw new AssertionError("No such event within " + RECEIVE_TIMEOUT_MILLIS + " ms");
    }

    private static String text(JsonNode data, String field) {
        var value = data.get(field);
        return value == null || value.isNull() ? null : value.asString();
    }

    private BigDecimal stockOf(String item) {
        return jdbc.sql("SELECT quantity FROM item_stock WHERE item_id = :item")
                .param("item", UUID.fromString(item))
                .query(BigDecimal.class)
                .single();
    }

    private ResultActions post(String path, String json) throws Exception {
        return mvc.perform(
                MockMvcRequestBuilders.post(path)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json)
                        .with(csrf())
                        .with(admin()));
    }

    private static String idOf(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
    }

    private String item(String name, String kind, String category) throws Exception {
        return idOf(
                post(
                        "/items",
                        """
                        {"name": "%s", "kind": "%s", "categoryId": "%s", "stockUnit": "g",
                         "minimumStock": "0"}
                        """
                                .formatted(name, kind, category)));
    }
}
