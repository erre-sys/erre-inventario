package ec.com.erre.inventory;

import static ec.com.erre.inventory.ApiTokens.admin;
import static ec.com.erre.inventory.ApiTokens.cashier;
import static ec.com.erre.inventory.ApiTokens.seller;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

/** The suppliers API end to end, each response checked against the contract. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class SupplierApiTest {

    private static final MediaType MERGE_PATCH =
            MediaType.parseMediaType("application/merge-patch+json");
    private static final String MISSING = "0b6f8c3e-4a51-4d1b-9a0e-6f2d3c1b7a10";
    private static final String SAN_PEDRO =
            """
            {"identificationType": "RUC", "identificationNumber": "1790012345001",
             "legalName": "Avícola San Pedro S.A.", "tradeName": "Huevos San Pedro",
             "contactName": "María Pérez", "phone": "+593 99 123 4567",
             "email": "ventas@sanpedro.ec", "creditDays": 15}
            """;

    @Autowired WebApplicationContext context;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc =
                MockMvcBuilders.webAppContextSetup(context)
                        .apply(SecurityMockMvcConfigurers.springSecurity())
                        .build();
    }

    private static String idOf(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
    }

    private ResultActions create(String json) throws Exception {
        return mvc.perform(
                post("/suppliers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json)
                        .with(csrf())
                        .with(admin()));
    }

    private ResultActions minimal(String type, String number, String legalName) throws Exception {
        return create(
                """
                {"identificationType": "%s", "identificationNumber": "%s", "legalName": "%s"}
                """
                        .formatted(type, number, legalName));
    }

    private ResultActions change(String id, String json) throws Exception {
        return mvc.perform(
                patch("/suppliers/" + id)
                        .contentType(MERGE_PATCH)
                        .content(json)
                        .with(csrf())
                        .with(admin()));
    }

    // --- Create and read ----------------------------------------------------------------------

    @Test
    void anAdminCreatesASupplier() throws Exception {
        create(SAN_PEDRO)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith("http://localhost/suppliers/")))
                .andExpect(jsonPath("$.identificationType").value("RUC"))
                .andExpect(jsonPath("$.identificationNumber").value("1790012345001"))
                .andExpect(jsonPath("$.legalName").value("Avícola San Pedro S.A."))
                .andExpect(jsonPath("$.email").value("ventas@sanpedro.ec"))
                .andExpect(jsonPath("$.address").value(nullValue()))
                .andExpect(jsonPath("$.creditDays").value(15))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.createdBy").value("eromero"))
                .andExpect(ApiContract.matches("Supplier"));
    }

    @Test
    void withoutCreditDaysTheSupplierIsCash() throws Exception {
        minimal("CEDULA", "1712345678", "Juan Pérez")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.creditDays").value(0))
                .andExpect(ApiContract.matches("Supplier"));
    }

    @Test
    void theCashierReadsSuppliers() throws Exception {
        var id = idOf(create(SAN_PEDRO));
        minimal("CEDULA", "1712345678", "Juan Pérez");

        mvc.perform(get("/suppliers/" + id).with(cashier()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.legalName").value("Avícola San Pedro S.A."))
                .andExpect(ApiContract.matches("Supplier"));
        mvc.perform(get("/suppliers").with(cashier()))
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath(
                                "$.content[*].legalName",
                                contains("Avícola San Pedro S.A.", "Juan Pérez")))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(ApiContract.matches("SupplierPage"));
        mvc.perform(get("/suppliers").param("text", "12345").with(cashier()))
                .andExpect(
                        jsonPath(
                                "$.content[*].legalName",
                                contains("Avícola San Pedro S.A.", "Juan Pérez")));
        mvc.perform(get("/suppliers").param("text", "huevos").with(cashier()))
                .andExpect(jsonPath("$.content[*].legalName", contains("Avícola San Pedro S.A.")));
    }

    @Test
    void theSellerCannotSeeSuppliers() throws Exception {
        mvc.perform(get("/suppliers").with(seller()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void onlyAnAdminCreatesOrChangesSuppliers() throws Exception {
        var id = idOf(create(SAN_PEDRO));

        mvc.perform(
                        post("/suppliers")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(SAN_PEDRO)
                                .with(csrf())
                                .with(cashier()))
                .andExpect(status().isForbidden());
        mvc.perform(
                        patch("/suppliers/" + id)
                                .contentType(MERGE_PATCH)
                                .content("{\"creditDays\": 1}")
                                .with(csrf())
                                .with(cashier()))
                .andExpect(status().isForbidden());
    }

    @Test
    void anUnknownSupplierIsNotFound() throws Exception {
        mvc.perform(get("/suppliers/" + MISSING).with(admin()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SUPPLIER_NOT_FOUND"))
                .andExpect(jsonPath("$.title").value("Proveedor no encontrado"))
                .andExpect(ApiContract.matches("Problem"));
    }

    // --- Validation ---------------------------------------------------------------------------

    @Test
    void theIdentificationIsUnique() throws Exception {
        create(SAN_PEDRO);

        minimal("RUC", "1790012345001", "Otro")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SUPPLIER_ALREADY_EXISTS"))
                .andExpect(
                        jsonPath("$.detail")
                                .value("Ya existe un proveedor con el RUC «1790012345001»."))
                .andExpect(jsonPath("$.instance").value("/suppliers"))
                .andExpect(ApiContract.matches("Problem"));
    }

    @Test
    void theNumberMustHaveTheFormatOfItsType() throws Exception {
        minimal("RUC", "1712345678", "Juan Pérez")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("identificationNumber"))
                .andExpect(jsonPath("$.errors[0].message", startsWith("No tiene el formato")))
                .andExpect(ApiContract.matches("Problem"));
    }

    @Test
    void invalidFieldsAreListed() throws Exception {
        create(
                        """
                        {"identificationType": "RUC", "identificationNumber": "1790-012",
                         "legalName": " ", "phone": "123", "email": "ventas",
                         "creditDays": 400}
                        """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("identificationNumber")))
                .andExpect(jsonPath("$.errors[*].field", hasItem("legalName")))
                .andExpect(jsonPath("$.errors[*].field", hasItem("phone")))
                .andExpect(jsonPath("$.errors[*].field", hasItem("email")))
                .andExpect(jsonPath("$.errors[*].field", hasItem("creditDays")))
                .andExpect(ApiContract.matches("Problem"));
        create("{\"identificationNumber\": \"1712345678\", \"legalName\": \"X\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("identificationType"))
                .andExpect(jsonPath("$.errors[0].message").value("Es obligatorio."));
    }

    // --- Update -------------------------------------------------------------------------------

    @Test
    void anAdminChangesOnlyWhatIsSentAndRemovesOptionalTexts() throws Exception {
        var id = idOf(create(SAN_PEDRO));

        change(id, "{\"creditDays\": 30, \"phone\": null, \"notes\": \"Entrega martes\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.creditDays").value(30))
                .andExpect(jsonPath("$.phone").value(nullValue()))
                .andExpect(jsonPath("$.notes").value("Entrega martes"))
                .andExpect(jsonPath("$.email").value("ventas@sanpedro.ec"))
                .andExpect(jsonPath("$.updatedBy").value("eromero"))
                .andExpect(jsonPath("$.updatedAt", notNullValue()))
                .andExpect(ApiContract.matches("Supplier"));
        change(id, "{\"active\": false}").andExpect(jsonPath("$.active").value(false));
        mvc.perform(get("/suppliers").param("active", "true").with(admin()))
                .andExpect(jsonPath("$.page.totalElements").value(0));
    }

    @Test
    void theIdentificationChangesWithItsTypeAndNumberTogether() throws Exception {
        var id = idOf(create(SAN_PEDRO));

        change(id, "{\"identificationNumber\": \"1790099999001\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("identificationType"))
                .andExpect(ApiContract.matches("Problem"));
        change(id, "{\"identificationType\": \"CEDULA\", \"identificationNumber\": \"1712345678\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.identificationType").value("CEDULA"));
    }

    @Test
    void requiredFieldsCannotBeRemovedAndAnEmptyPatchIsRefused() throws Exception {
        var id = idOf(create(SAN_PEDRO));

        change(id, "{\"legalName\": null}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("legalName"))
                .andExpect(jsonPath("$.errors[0].message").value("No puede ser nulo."));
        change(id, "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Envía al menos un campo para cambiar."));
        change(id, "{\"rating\": 5}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("rating"));
    }

    @Test
    void aPatchMustBeAMergePatch() throws Exception {
        var id = idOf(create(SAN_PEDRO));

        mvc.perform(
                        patch("/suppliers/" + id)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"creditDays\": 1}")
                                .with(csrf())
                                .with(admin()))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
    }
}
