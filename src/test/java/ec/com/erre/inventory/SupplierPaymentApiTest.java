package ec.com.erre.inventory;

import static ec.com.erre.inventory.ApiTokens.admin;
import static ec.com.erre.inventory.ApiTokens.cashier;
import static ec.com.erre.inventory.ApiTokens.seller;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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

/** Payments to suppliers and what is owed, through the API, checked against the contract. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class SupplierPaymentApiTest {

    /** Dates relative to today, so the tests do not expire: overdue is due before today. */
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("America/Guayaquil"));

    @Autowired WebApplicationContext context;

    private MockMvc mvc;
    private String egg;
    private String supplier;

    @BeforeEach
    void setUp() throws Exception {
        mvc =
                MockMvcBuilders.webAppContextSetup(context)
                        .apply(SecurityMockMvcConfigurers.springSecurity())
                        .build();
        var dairy = idOf(send(post("/item-categories"), "{\"name\": \"Lácteos\"}"));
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

    /** A confirmed purchase of 10 eggs at 0.50, without VAT: 5.00, due 15 days after the date. */
    private String confirmed(LocalDate date) throws Exception {
        var id =
                idOf(
                        send(
                                post("/purchases"),
                                """
                                {"supplierId": "%s", "date": "%s",
                                 "items": [{"itemId": "%s", "unit": "unit", "quantity": "10",
                                            "unitPrice": "0.50", "vatRate": "0"}]}
                                """
                                        .formatted(supplier, date, egg)));
        send(post("/purchases/" + id + "/confirm"), "");
        return id;
    }

    private String payment(String purchase, String amount) {
        return """
        {"supplierId": "%s", "date": "%s", "method": "TRANSFER", "reference": "000123",
         "allocations": [{"purchaseId": "%s", "amount": "%s"}]}
        """
                .formatted(supplier, TODAY, purchase, amount);
    }

    @Test
    void aPaymentLowersWhatIsOwedOfThePurchase() throws Exception {
        var purchase = confirmed(TODAY.minusDays(1));

        send(post("/supplier-payments"), payment(purchase, "3"))
                .andExpect(status().isCreated())
                .andExpect(
                        header().string(
                                        "Location",
                                        startsWith("http://localhost/supplier-payments/")))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.amount").value("3.00"))
                .andExpect(jsonPath("$.allocations[0].amount").value("3.00"))
                .andExpect(jsonPath("$.supplier.legalName").value("Avícola San Pedro S.A."))
                .andExpect(jsonPath("$.createdBy").value("eromero"))
                .andExpect(ApiContract.matches("SupplierPayment"));
        mvc.perform(get("/purchases/" + purchase).with(cashier()))
                .andExpect(jsonPath("$.paid").value("3.00"))
                .andExpect(jsonPath("$.balance").value("2.00"))
                .andExpect(jsonPath("$.paymentStatus").value("PARTIAL"))
                .andExpect(ApiContract.matches("Purchase"));
        mvc.perform(get("/purchases").param("payable", "true").with(admin()))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].balance").value("2.00"))
                .andExpect(ApiContract.matches("PurchasePage"));
        mvc.perform(get("/purchases").param("payable", "false").with(admin()))
                .andExpect(jsonPath("$.content.length()").value(0));
        var other = confirmed(TODAY.minusDays(2));
        send(post("/supplier-payments"), payment(other, "1"));
        mvc.perform(get("/supplier-payments").param("purchase", purchase).with(cashier()))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].allocations[0].purchaseId").value(purchase))
                .andExpect(ApiContract.matches("SupplierPaymentPage"));
    }

    @Test
    void thePayablesAddWhatIsOwedAndWhatIsOverdue() throws Exception {
        confirmed(TODAY.minusDays(1));
        confirmed(TODAY.minusDays(30));

        mvc.perform(get("/payables").with(cashier()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].purchases").value(2))
                .andExpect(jsonPath("$[0].balance").value("10.00"))
                .andExpect(jsonPath("$[0].overdue").value("5.00"))
                .andExpect(jsonPath("$[0].nextDueDate").value(TODAY.minusDays(15).toString()))
                .andExpect(ApiContract.matches("PayableList"));
        mvc.perform(get("/purchases").param("overdue", "true").with(admin()))
                .andExpect(jsonPath("$.content.length()").value(1));
    }

    @Test
    void voidingThePaymentLetsThePurchaseBeVoided() throws Exception {
        var purchase = confirmed(TODAY.minusDays(1));
        var payment = idOf(send(post("/supplier-payments"), payment(purchase, "5")));

        send(post("/purchases/" + purchase + "/void"), "{\"reason\": \"Factura errada\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PURCHASE_HAS_PAYMENTS"))
                .andExpect(ApiContract.matches("Problem"));
        send(post("/supplier-payments/" + payment + "/void"), "{\"reason\": \"Factura errada\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VOIDED"))
                .andExpect(jsonPath("$.voidReason").value("Factura errada"))
                .andExpect(ApiContract.matches("SupplierPayment"));
        send(post("/supplier-payments/" + payment + "/void"), "{\"reason\": \"Otra vez\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PAYMENT_ALREADY_VOIDED"));
        send(post("/purchases/" + purchase + "/void"), "{\"reason\": \"Factura errada\"}")
                .andExpect(status().isOk());
        mvc.perform(get("/supplier-payments").param("status", "VOIDED").with(admin()))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(ApiContract.matches("SupplierPaymentPage"));
    }

    @Test
    void theAllocationsAreCheckedWithTheirIndex() throws Exception {
        var purchase = confirmed(TODAY.minusDays(1));

        send(post("/supplier-payments"), payment(purchase, "5.01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("allocations[0].amount"))
                .andExpect(jsonPath("$.errors[0].message", startsWith("Es más de lo que se debe")))
                .andExpect(ApiContract.matches("Problem"));
        send(post("/supplier-payments"), payment(purchase, "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("allocations[0].amount"));
        send(post("/supplier-payments"), payment("0b6f8c3e-4a51-4d1b-9a0e-6f2d3c1b7a10", "1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("allocations[0].purchaseId"))
                .andExpect(jsonPath("$.errors[0].message").value("No existe esa compra."));
    }

    @Test
    void onlyTheAdminPaysAndTheSellerDoesNotSeePayments() throws Exception {
        var purchase = confirmed(TODAY.minusDays(1));

        mvc.perform(
                        post("/supplier-payments")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(payment(purchase, "1"))
                                .with(csrf())
                                .with(cashier()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/supplier-payments").with(cashier())).andExpect(status().isOk());
        mvc.perform(get("/payables").with(seller())).andExpect(status().isForbidden());
    }

    @Test
    void anUnknownPaymentIsNotFound() throws Exception {
        mvc.perform(get("/supplier-payments/0b6f8c3e-4a51-4d1b-9a0e-6f2d3c1b7a10").with(admin()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SUPPLIER_PAYMENT_NOT_FOUND"))
                .andExpect(ApiContract.matches("Problem"));
    }
}
