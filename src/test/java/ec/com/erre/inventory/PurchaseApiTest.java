package ec.com.erre.inventory;

import static ec.com.erre.inventory.ApiTokens.admin;
import static ec.com.erre.inventory.ApiTokens.cashier;
import static ec.com.erre.inventory.ApiTokens.seller;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

/** Purchases, stock and kardex through the API, each response checked against the contract. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class PurchaseApiTest {

    @Autowired WebApplicationContext context;

    private MockMvc mvc;
    private String egg;
    private String flour;
    private String focaccia;
    private String supplier;

    @BeforeEach
    void setUp() throws Exception {
        mvc =
                MockMvcBuilders.webAppContextSetup(context)
                        .apply(SecurityMockMvcConfigurers.springSecurity())
                        .build();
        var dairy = idOf(send(post("/item-categories"), "{\"name\": \"Lácteos\"}"));
        egg = item("Huevo", "PURCHASED", dairy, "unit", "60");
        flour = item("Harina", "PURCHASED", dairy, "g", "0");
        focaccia = item("Focaccia", "PREPARED", dairy, "unit", "0");
        supplier =
                idOf(
                        send(
                                post("/suppliers"),
                                """
                                {"identificationType": "RUC", "identificationNumber": "1790012345001",
                                 "legalName": "Avícola San Pedro S.A.", "creditDays": 15}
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

    private String item(String name, String kind, String category, String unit, String minimum)
            throws Exception {
        return idOf(
                send(
                        post("/items"),
                        """
                        {"name": "%s", "kind": "%s", "categoryId": "%s", "stockUnit": "%s",
                         "minimumStock": "%s"}
                        """
                                .formatted(name, kind, category, unit, minimum)));
    }

    /** 30 eggs + 15 free at 0.1817 without VAT, and 2 kg of flour at 1.20 + 15 % VAT. */
    private String purchase() {
        return """
        {"supplierId": "%s", "date": "2026-11-28", "invoiceNumber": "001-002-12345",
         "items": [
           {"itemId": "%s", "unit": "unit", "quantity": "30", "bonusQuantity": "15",
            "unitPrice": "0.1817", "vatRate": "0"},
           {"itemId": "%s", "unit": "kg", "quantity": "2", "unitPrice": "1.20",
            "vatRate": "15"}]}
        """
                .formatted(supplier, egg, flour);
    }

    private ResultActions action(String id, String action, String json) throws Exception {
        return send(post("/purchases/" + id + "/" + action), json);
    }

    @Test
    void aDraftShowsTheCostOfEachLineAndDoesNotMoveTheStock() throws Exception {
        send(post("/purchases"), purchase())
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith("http://localhost/purchases/")))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.dueDate").value("2026-12-13"))
                .andExpect(jsonPath("$.supplier.legalName").value("Avícola San Pedro S.A."))
                .andExpect(jsonPath("$.items[0].net").value("5.45"))
                .andExpect(jsonPath("$.items[0].stockQuantity").value("45"))
                .andExpect(jsonPath("$.items[0].unitCost").value("0.1211"))
                .andExpect(jsonPath("$.items[1].vat").value("0.36"))
                .andExpect(jsonPath("$.items[1].stockQuantity").value("2000"))
                .andExpect(jsonPath("$.items[1].stockUnit").value("g"))
                .andExpect(jsonPath("$.total").value("8.21"))
                .andExpect(ApiContract.matches("Purchase"));
        mvc.perform(get("/stock").param("text", "huevo").with(admin()))
                .andExpect(jsonPath("$.content[0].quantity").value("0"));
    }

    @Test
    void confirmingPutsTheStockInAndTheKardexShowsIt() throws Exception {
        var id = idOf(send(post("/purchases"), purchase()));

        action(id, "confirm", "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.confirmedBy").value("eromero"))
                .andExpect(ApiContract.matches("Purchase"));

        mvc.perform(get("/stock").with(seller()))
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.content[*].item.name", contains("Focaccia", "Harina", "Huevo")))
                .andExpect(jsonPath("$.content[2].quantity").value("45"))
                .andExpect(jsonPath("$.content[2].averageCost").value("0.1211"))
                .andExpect(jsonPath("$.content[2].low").value(true))
                .andExpect(jsonPath("$.content[1].averageCostWithVat").value("0.0014"))
                .andExpect(ApiContract.matches("StockPage"));
        mvc.perform(get("/stock").param("low", "true").with(cashier()))
                .andExpect(jsonPath("$.content[*].item.name", contains("Huevo")));
        mvc.perform(get("/items/" + egg + "/movements").with(cashier()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].type").value("PURCHASE"))
                .andExpect(jsonPath("$.content[0].direction").value("IN"))
                .andExpect(jsonPath("$.content[0].balance").value("45"))
                .andExpect(jsonPath("$.content[0].document.type").value("PURCHASE"))
                .andExpect(ApiContract.matches("MovementPage"));
        mvc.perform(get("/purchases").param("status", "CONFIRMED").with(cashier()))
                .andExpect(jsonPath("$.content[0].lines").value(2))
                .andExpect(jsonPath("$.content[0].total").value("8.21"))
                .andExpect(ApiContract.matches("PurchasePage"));
    }

    @Test
    void aConfirmedPurchaseCannotChangeAndVoidingItTakesTheStockBack() throws Exception {
        var id = idOf(send(post("/purchases"), purchase()));
        action(id, "confirm", "");

        send(put("/purchases/" + id), purchase())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_PURCHASE_STATE"))
                .andExpect(jsonPath("$.detail", startsWith("La compra ")))
                .andExpect(ApiContract.matches("Problem"));
        action(id, "void", "{\"reason\": \"Factura repetida\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VOIDED"))
                .andExpect(jsonPath("$.voidReason").value("Factura repetida"))
                .andExpect(ApiContract.matches("Purchase"));
        mvc.perform(get("/items/" + egg + "/movements").with(admin()))
                .andExpect(jsonPath("$.content[0].type").value("PURCHASE_VOID"))
                .andExpect(jsonPath("$.content[0].balance").value("0"));
    }

    @Test
    void aDraftIsReplaced() throws Exception {
        var id = idOf(send(post("/purchases"), purchase()));

        send(
                        put("/purchases/" + id),
                        """
                        {"supplierId": "%s", "date": "2026-11-29",
                         "items": [{"itemId": "%s", "unit": "unit", "quantity": "12",
                                    "unitPrice": "0.20", "vatRate": "0"}]}
                        """
                                .formatted(supplier, egg))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.invoiceNumber").value(nullValue()));
    }

    @Test
    void theLinesAreCheckedWithTheirIndex() throws Exception {
        send(
                        post("/purchases"),
                        """
                        {"supplierId": "%s", "date": "2026-11-28",
                         "items": [{"itemId": "%s", "unit": "kg", "quantity": "1",
                                    "unitPrice": "1", "vatRate": "0"}]}
                        """
                                .formatted(supplier, egg))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("items[0].unit"))
                .andExpect(jsonPath("$.errors[0].message", startsWith("La unidad no es")))
                .andExpect(ApiContract.matches("Problem"));
        send(
                        post("/purchases"),
                        """
                        {"supplierId": "%s", "date": "2026-11-28",
                         "items": [{"itemId": "%s", "unit": "unit", "quantity": "1",
                                    "unitPrice": "1", "vatRate": "0"}]}
                        """
                                .formatted(supplier, focaccia))
                .andExpect(jsonPath("$.errors[0].field").value("items[0].itemId"))
                .andExpect(
                        jsonPath(
                                "$.errors[0].message",
                                startsWith("Las preparaciones no se compran")));
        send(
                        post("/purchases"),
                        """
                        {"supplierId": "%s", "date": "2026-11-28",
                         "items": [{"itemId": "%s", "unit": "unit", "quantity": "0",
                                    "unitPrice": "1.12345", "vatRate": "100"}]}
                        """
                                .formatted(supplier, egg))
                .andExpect(status().isBadRequest())
                .andExpect(
                        jsonPath(
                                "$.errors[*].field",
                                containsInAnyOrder(
                                        "items[0].quantity",
                                        "items[0].unitPrice",
                                        "items[0].vatRate")));
    }

    @Test
    void onlyTheAdminWritesPurchases() throws Exception {
        mvc.perform(
                        post("/purchases")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(purchase())
                                .with(csrf())
                                .with(cashier()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/purchases").with(seller())).andExpect(status().isForbidden());
    }

    @Test
    void anUnknownPurchaseIsNotFound() throws Exception {
        mvc.perform(get("/purchases/0b6f8c3e-4a51-4d1b-9a0e-6f2d3c1b7a10").with(admin()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PURCHASE_NOT_FOUND"));
    }
}
