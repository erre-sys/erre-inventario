package ec.com.erre.inventory;

import static ec.com.erre.inventory.ApiTokens.admin;
import static ec.com.erre.inventory.ApiTokens.cashier;
import static ec.com.erre.inventory.ApiTokens.seller;
import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

/** The alerts of the bell through the API, checked against the contract. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class AlertApiTest {

    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("America/Guayaquil"));

    @Autowired WebApplicationContext context;

    private MockMvc mvc;
    private String dairy;
    private String supplier;

    @BeforeEach
    void setUp() throws Exception {
        mvc =
                MockMvcBuilders.webAppContextSetup(context)
                        .apply(SecurityMockMvcConfigurers.springSecurity())
                        .build();
        dairy = idOf(send(post("/item-categories"), "{\"name\": \"Básicos\"}"));
        supplier =
                idOf(
                        send(
                                post("/suppliers"),
                                """
                                {"identificationType": "RUC", "identificationNumber": "1790012345001",
                                 "legalName": "Molinos del Ecuador", "creditDays": 15}
                                """));
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String json)
            throws Exception {
        return mvc.perform(
                request.contentType(MediaType.APPLICATION_JSON)
                        .content(json)
                        .with(csrf())
                        .with(admin()));
    }

    private static String idOf(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
    }

    private String item(String name, String unit, String minimum, boolean lots) throws Exception {
        return idOf(
                send(
                        post("/items"),
                        """
                        {"name": "%s", "kind": "PURCHASED", "categoryId": "%s", "stockUnit": "%s",
                         "minimumStock": "%s", "tracksLots": %s}
                        """
                                .formatted(name, dairy, unit, minimum, lots)));
    }

    /** A confirmed purchase of 10 at 0.50 (5.00), dated that day, due 15 days later. */
    private void bought(String item, String unit, LocalDate date, LocalDate expiry)
            throws Exception {
        var lot = expiry == null ? "" : ", \"expiryDate\": \"%s\"".formatted(expiry);
        var id =
                idOf(
                        send(
                                post("/purchases"),
                                """
                                {"supplierId": "%s", "date": "%s",
                                 "items": [{"itemId": "%s", "unit": "%s", "quantity": "10",
                                            "unitPrice": "0.50", "vatRate": "0"%s}]}
                                """
                                        .formatted(supplier, date, item, unit, lot)));
        send(post("/purchases/" + id + "/confirm"), "").andExpect(status().isOk());
    }

    @Test
    void theAlertsGoFromTheMostUrgent() throws Exception {
        item("Huevo", "unit", "60", false);
        var milk = item("Leche", "l", "0", true);
        var flour = item("Harina", "kg", "0", false);
        bought(milk, "l", TODAY, TODAY.minusDays(1));
        bought(milk, "l", TODAY, TODAY.plusDays(3));
        bought(flour, "kg", TODAY.minusDays(30), null);
        bought(flour, "kg", TODAY.minusDays(10), null);

        mvc.perform(get("/alerts").with(cashier()))
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath(
                                "$[*].kind",
                                contains(
                                        "LOT_EXPIRED",
                                        "PURCHASE_OVERDUE",
                                        "LOW_STOCK",
                                        "LOT_EXPIRING",
                                        "PURCHASE_DUE")))
                .andExpect(jsonPath("$[0].severity").value("DANGER"))
                .andExpect(
                        jsonPath("$[0].detail").value("1 ingreso vencido que todavía hay: Leche."))
                .andExpect(
                        jsonPath("$[1].detail")
                                .value("1 compra vencida por $ 5.00: Molinos del Ecuador."))
                .andExpect(jsonPath("$[2].title").value("Queda poco"))
                .andExpect(jsonPath("$[2].detail").value("1 ingrediente bajo su mínimo: Huevo."))
                .andExpect(
                        jsonPath("$[3].detail")
                                .value("1 ingreso vence en los próximos 7 días: Leche."))
                .andExpect(jsonPath("$[4].severity").value("WARNING"))
                .andExpect(ApiContract.matches("AlertList"));
    }

    @Test
    void whoDoesNotSeeThePaymentsDoesNotSeeThePurchases() throws Exception {
        var flour = item("Harina", "kg", "0", false);
        bought(flour, "kg", TODAY.minusDays(30), null);

        mvc.perform(get("/alerts").with(seller()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
}
