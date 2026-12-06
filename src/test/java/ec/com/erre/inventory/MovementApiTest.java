package ec.com.erre.inventory;

import static ec.com.erre.inventory.ApiTokens.admin;
import static ec.com.erre.inventory.ApiTokens.cashier;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

/** Exits, adjustments and productions through the API, checked against the contract. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class MovementApiTest {

    @Autowired WebApplicationContext context;

    private MockMvc mvc;
    private String egg;
    private String flour;
    private String dough;

    @BeforeEach
    void setUp() throws Exception {
        mvc =
                MockMvcBuilders.webAppContextSetup(context)
                        .apply(SecurityMockMvcConfigurers.springSecurity())
                        .build();
        var bakery = idOf(post("/item-categories", "{\"name\": \"Panadería\"}", admin()));
        egg = item("Huevo", "PURCHASED", bakery, "unit");
        flour = item("Harina", "PURCHASED", bakery, "g");
        dough = item("Masa de focaccia", "PREPARED", bakery, "g");
        var supplier =
                idOf(
                        post(
                                "/suppliers",
                                """
                                {"identificationType": "CEDULA", "identificationNumber": "1712345678",
                                 "legalName": "Juan Pérez"}
                                """,
                                admin()));
        var purchase =
                idOf(
                        post(
                                "/purchases",
                                """
                                {"supplierId": "%s", "date": "2026-11-28", "items": [
                                  {"itemId": "%s", "unit": "unit", "quantity": "30", "unitPrice": "0.15", "vatRate": "0"},
                                  {"itemId": "%s", "unit": "kg", "quantity": "5", "unitPrice": "1.20", "vatRate": "15"}]}
                                """
                                        .formatted(supplier, egg, flour),
                                admin()));
        post("/purchases/" + purchase + "/confirm", "", admin());
    }

    private ResultActions post(String path, String json, RequestPostProcessor who)
            throws Exception {
        return mvc.perform(
                MockMvcRequestBuilders.post(path)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json)
                        .with(csrf())
                        .with(who));
    }

    private static String idOf(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
    }

    private String item(String name, String kind, String category, String unit) throws Exception {
        return idOf(
                post(
                        "/items",
                        """
                        {"name": "%s", "kind": "%s", "categoryId": "%s", "stockUnit": "%s",
                         "minimumStock": "0"}
                        """
                                .formatted(name, kind, category, unit),
                        admin()));
    }

    @Test
    void theCashierRegistersWasteWithItsReason() throws Exception {
        post(
                        "/stock-outputs",
                        """
                        {"itemId": "%s", "reason": "WASTE", "quantity": "2", "unit": "unit",
                         "note": "Se rompieron al descargar"}
                        """
                                .formatted(egg),
                        cashier())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("WASTE"))
                .andExpect(jsonPath("$.direction").value("OUT"))
                .andExpect(jsonPath("$.balance").value("28"))
                .andExpect(jsonPath("$.unitCost").value("0.15"))
                .andExpect(ApiContract.matches("Movement"));
        post(
                        "/stock-outputs",
                        "{\"itemId\": \"%s\", \"reason\": \"WASTE\", \"quantity\": \"1\", \"unit\": \"unit\"}"
                                .formatted(egg),
                        cashier())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("note"))
                .andExpect(jsonPath("$.errors[0].message").value("Escribe el motivo."));
    }

    @Test
    void anExitWithoutEnoughStockIsRefused() throws Exception {
        post(
                        "/stock-outputs",
                        "{\"itemId\": \"%s\", \"reason\": \"CONSUMPTION\", \"quantity\": \"31\", \"unit\": \"unit\"}"
                                .formatted(egg),
                        admin())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"))
                .andExpect(
                        jsonPath("$.detail")
                                .value(
                                        "No hay suficiente «Huevo»: hay 30 unit y se necesitan 31 unit."))
                .andExpect(ApiContract.matches("Problem"));
    }

    @Test
    void onlyTheAdminAdjustsToACount() throws Exception {
        var adjustment =
                "{\"itemId\": \"%s\", \"countedQuantity\": \"4.5\", \"unit\": \"kg\", \"note\": \"Conteo\"}"
                        .formatted(flour);

        post("/stock-adjustments", adjustment, cashier()).andExpect(status().isForbidden());
        post("/stock-adjustments", adjustment, admin())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("ADJUSTMENT"))
                .andExpect(jsonPath("$.quantity").value("500"))
                .andExpect(jsonPath("$.balance").value("4500"))
                .andExpect(ApiContract.matches("Movement"));
        post("/stock-adjustments", adjustment, admin())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("countedQuantity"));
    }

    @Test
    void aBatchMovesTheStockAndIsListed() throws Exception {
        var production =
                post(
                                "/productions",
                                """
                                {"itemId": "%s", "quantity": "1.2", "unit": "kg", "consumptions": [
                                  {"itemId": "%s", "quantity": "1", "unit": "kg"},
                                  {"itemId": "%s", "quantity": "4", "unit": "unit"}]}
                                """
                                        .formatted(dough, flour, egg),
                                admin())
                        .andExpect(status().isCreated())
                        .andExpect(
                                header().string(
                                                "Location",
                                                startsWith("http://localhost/productions/")))
                        .andExpect(jsonPath("$.quantity").value("1200"))
                        .andExpect(jsonPath("$.cost").value("1.8"))
                        .andExpect(jsonPath("$.unitCost").value("0.0015"))
                        .andExpect(jsonPath("$.consumptions[0].quantity").value("1000"))
                        .andExpect(ApiContract.matches("Production"));
        var id = idOf(production);

        mvc.perform(get("/productions/" + id).with(cashier()))
                .andExpect(status().isOk())
                .andExpect(ApiContract.matches("Production"));
        mvc.perform(get("/productions").param("item", dough).with(cashier()))
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(ApiContract.matches("ProductionPage"));
        mvc.perform(get("/items/" + dough + "/movements").with(admin()))
                .andExpect(jsonPath("$.content[0].type").value("PRODUCTION_OUTPUT"))
                .andExpect(jsonPath("$.content[0].document.type").value("PRODUCTION"));
    }

    @Test
    void aBatchOfAPreparationWithPortionsCountsItsPax() throws Exception {
        mvc.perform(
                        MockMvcRequestBuilders.patch("/items/" + dough)
                                .contentType("application/merge-patch+json")
                                .content("{\"portionSize\": \"300\"}")
                                .with(csrf())
                                .with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.portionSize").value("300"))
                .andExpect(ApiContract.matches("Item"));

        post(
                        "/productions",
                        """
                        {"itemId": "%s", "quantity": "4", "unit": "kg", "consumptions": [
                          {"itemId": "%s", "quantity": "1", "unit": "kg"}]}
                        """
                                .formatted(dough, flour),
                        admin())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.portionSize").value("300"))
                .andExpect(jsonPath("$.portions").value(13))
                .andExpect(jsonPath("$.leftover").value("100"))
                .andExpect(ApiContract.matches("Production"));
    }

    @Test
    void onlyAPreparationHasPortions() throws Exception {
        mvc.perform(
                        MockMvcRequestBuilders.patch("/items/" + flour)
                                .contentType("application/merge-patch+json")
                                .content("{\"portionSize\": \"300\"}")
                                .with(csrf())
                                .with(admin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("portionSize"))
                .andExpect(
                        jsonPath("$.errors[0].message")
                                .value("Solo las preparaciones se sirven en porciones."));
    }

    @Test
    void onlyPreparedItemsAreProduced() throws Exception {
        post(
                        "/productions",
                        """
                        {"itemId": "%s", "quantity": "1", "unit": "unit",
                         "consumptions": [{"itemId": "%s", "quantity": "1", "unit": "g"}]}
                        """
                                .formatted(egg, flour),
                        admin())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("itemId"))
                .andExpect(
                        jsonPath("$.errors[0].message")
                                .value("Solo se producen insumos elaborados."));
    }

    @Test
    void anUnknownProductionIsNotFound() throws Exception {
        mvc.perform(get("/productions/0b6f8c3e-4a51-4d1b-9a0e-6f2d3c1b7a10").with(admin()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PRODUCTION_NOT_FOUND"));
    }
}
