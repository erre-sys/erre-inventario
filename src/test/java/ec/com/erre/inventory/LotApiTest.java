package ec.com.erre.inventory;

import static ec.com.erre.inventory.ApiTokens.admin;
import static ec.com.erre.inventory.ApiTokens.seller;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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

/** Lots and expiry dates through the API, checked against the contract. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class LotApiTest {

    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("America/Guayaquil"));

    @Autowired WebApplicationContext context;

    private MockMvc mvc;
    private String milk;
    private String egg;
    private String supplier;

    @BeforeEach
    void setUp() throws Exception {
        mvc =
                MockMvcBuilders.webAppContextSetup(context)
                        .apply(SecurityMockMvcConfigurers.springSecurity())
                        .build();
        var dairy = idOf(send(post("/item-categories"), "{\"name\": \"Lácteos\"}"));
        milk =
                idOf(
                        send(
                                        post("/items"),
                                        """
                                        {"name": "Leche", "kind": "PURCHASED", "categoryId": "%s",
                                         "stockUnit": "ml", "minimumStock": "0", "tracksLots": true}
                                        """
                                                .formatted(dairy))
                                .andExpect(jsonPath("$.tracksLots").value(true))
                                .andExpect(ApiContract.matches("Item")));
        egg =
                idOf(
                        send(
                                post("/items"),
                                """
                                {"name": "Huevo", "kind": "PURCHASED", "categoryId": "%s",
                                 "stockUnit": "unit", "minimumStock": "0"}
                                """
                                        .formatted(dairy)));
        supplier =
                idOf(
                        send(
                                post("/suppliers"),
                                """
                                {"identificationType": "RUC", "identificationNumber": "1790012345001",
                                 "legalName": "Lácteos del Valle", "creditDays": 0}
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

    /** A confirmed purchase of liters of milk that expire that day. */
    private String bought(String liters, LocalDate expiry) throws Exception {
        var id =
                idOf(
                        send(
                                post("/purchases"),
                                """
                                {"supplierId": "%s", "date": "%s",
                                 "items": [{"itemId": "%s", "unit": "l", "quantity": "%s",
                                            "unitPrice": "1.10", "vatRate": "0",
                                            "lotCode": "L-%s", "expiryDate": "%s"}]}
                                """
                                        .formatted(supplier, TODAY, milk, liters, liters, expiry)));
        send(post("/purchases/" + id + "/confirm"), "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].expiryDate").value(expiry.toString()))
                .andExpect(ApiContract.matches("Purchase"));
        return id;
    }

    @Test
    void exitsTakeTheLotThatExpiresFirst() throws Exception {
        bought("10", TODAY.plusDays(20));
        bought("4", TODAY.plusDays(3));

        send(
                        post("/stock-outputs"),
                        """
                        {"itemId": "%s", "reason": "CONSUMPTION", "quantity": "5", "unit": "l"}
                        """
                                .formatted(milk))
                .andExpect(status().isCreated());

        mvc.perform(get("/lots").param("item", milk).with(seller()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].quantity").value("9000"))
                .andExpect(jsonPath("$.content[0].received").value("10000"))
                .andExpect(jsonPath("$.content[0].code").value("L-10"))
                .andExpect(jsonPath("$.content[0].source.type").value("PURCHASE"))
                .andExpect(ApiContract.matches("LotPage"));
    }

    @Test
    void theLotsThatExpireSoonAreListedFirst() throws Exception {
        bought("1", TODAY.plusDays(30));
        bought("1", TODAY.minusDays(1));
        bought("1", TODAY.plusDays(2));

        mvc.perform(get("/lots").param("expiringBy", TODAY.plusDays(7).toString()).with(admin()))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].expiryDate").value(TODAY.minusDays(1).toString()))
                .andExpect(jsonPath("$.content[1].expiryDate").value(TODAY.plusDays(2).toString()));
    }

    @Test
    void aPurchaseWhoseLotStartedToLeaveCannotBeVoided() throws Exception {
        var purchase = bought("2", TODAY.plusDays(5));
        send(
                post("/stock-outputs"),
                """
                {"itemId": "%s", "reason": "CONSUMPTION", "quantity": "1", "unit": "l"}
                """
                        .formatted(milk));

        send(post("/purchases/" + purchase + "/void"), "{\"reason\": \"Error\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LOT_ALREADY_USED"))
                .andExpect(ApiContract.matches("Problem"));
    }

    @Test
    void theExpiryIsRequiredOnlyForItemsWithLots() throws Exception {
        send(
                        post("/purchases"),
                        """
                        {"supplierId": "%s", "date": "%s",
                         "items": [{"itemId": "%s", "unit": "l", "quantity": "1",
                                    "unitPrice": "1", "vatRate": "0"},
                                   {"itemId": "%s", "unit": "unit", "quantity": "1",
                                    "unitPrice": "1", "vatRate": "0", "expiryDate": "%s"}]}
                        """
                                .formatted(supplier, TODAY, milk, egg, TODAY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("items[0].expiryDate"))
                .andExpect(ApiContract.matches("Problem"));
    }

    @Test
    void anItemWithLotsKeepsThem() throws Exception {
        mvc.perform(
                        patch("/items/" + milk)
                                .contentType("application/merge-patch+json")
                                .content("{\"tracksLots\": false}")
                                .with(csrf())
                                .with(admin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("tracksLots"));
        mvc.perform(
                        patch("/items/" + egg)
                                .contentType("application/merge-patch+json")
                                .content("{\"tracksLots\": true}")
                                .with(csrf())
                                .with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tracksLots").value(true));
    }
}
