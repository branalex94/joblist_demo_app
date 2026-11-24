package co.brandon.bolsatrabajo.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;

import co.brandon.bolsatrabajo.ApiContractIntegrationTest;
import tools.jackson.databind.JsonNode;

/**
 * Contrato de la revocación de la verificación de una empresa y del listado por estado: éxito, errores con su
 * {@code code} del catálogo y los efectos sobre la cuenta, las ofertas, el aviso y el historial.
 */
class AdminCompanyVerificationContractTest extends ApiContractIntegrationTest {
    private static final String REASON = """
            {"reason":"El NIT resultó falso"}""";
    private static final String REQUEST = """
            {"companyName":"Ferretería El Puente","taxId":"900123456","checkDigit":"7"}""";

    private record Company(String phone, String token, long accountId, long verificationId) {}

    private long categoryId(String admin) throws Exception {
        long id = dataOf(json(post("/api/admin/categories"), admin, """
                {"name":"Categoría revocación %d"}""".formatted(System.nanoTime() % 1_000_000))).get("id").asLong();
        categoryIds.add(id);
        return id;
    }

    /** Una empresa cuya verificación está en el estado pedido, tal como la deja el flujo real de solicitud y revisión. */
    private Company company(String admin, String finalStatus) throws Exception {
        String phone = verifiedAccount();
        String token = tokenOf(phone);
        long verification = dataOf(json(post("/api/me/company-verification"), token, REQUEST)).get("id").asLong();
        if (!finalStatus.equals("PENDING")) {
            boolean approve = !finalStatus.equals("REJECTED");
            json(patch("/api/admin/company-verifications/" + verification), admin, approve
                    ? "{\"approved\":true,\"reason\":\"Documentos válidos\"}"
                    : "{\"approved\":false,\"reason\":\"Falta información\"}");
        }
        if (finalStatus.equals("REVOKED")) {
            json(patch("/api/admin/company-verifications/" + verification + "/revocation"), admin, REASON);
        }
        long account = dataOf(send(get("/api/me"), token)).get("id").asLong();
        return new Company(phone, token, account, verification);
    }

    private long publish(String admin, Company company, long category, String type, boolean approve) throws Exception {
        long offer = dataOf(json(post("/api/offers"), company.token(), """
                {"type":"%s","categoryId":%d,"title":"Oferta %s","description":"Descripción",
                 "responsibilities":"Responsabilidades","municipality":"Puerto Asís","salaryMin":null,
                 "salaryMax":null,"address":null}""".formatted(type, category, type))).get("id").asLong();
        if (approve) {
            json(patch("/api/admin/offers/" + offer + "/review"), admin, """
                    {"approved":true,"reason":"Cumple las reglas"}""");
        }
        return offer;
    }

    private String revocationPath(long verification) {
        return "/api/admin/company-verifications/" + verification + "/revocation";
    }

    // ---- revocar ------------------------------------------------------------------------------------------

    @Test
    void revokingAVerifiedCompanyIs200AndTakesAwayTheRoleTheOffersAndTheContact() throws Exception {
        String admin = adminToken();
        Company company = company(admin, "VERIFIED");
        long category = categoryId(admin);
        long job = publish(admin, company, category, "JOB", true);
        long service = publish(admin, company, category, "SERVICE", true);
        String applicant = tokenOf(verifiedAccount());
        long application = dataOf(json(post("/api/applications"), applicant, """
                {"offerId":%d}""".formatted(job))).get("id").asLong();

        expectOk(json(patch(revocationPath(company.verificationId())), admin, REASON), 200,
                revocationPath(company.verificationId()))
                .andExpect(jsonPath("$.data.id").value(company.verificationId()))
                .andExpect(jsonPath("$.data.status").value("REVOKED"))
                .andExpect(jsonPath("$.data.reviewReason").value("El NIT resultó falso"))
                .andExpect(jsonPath("$.data.reviewedBy").isNotEmpty())
                .andExpect(jsonPath("$.data.reviewedAt").isNotEmpty())
                .andExpect(jsonPath("$.details").isEmpty());

        // La cuenta pierde el rol aunque su token anterior siga vigente.
        expectOk(send(get("/api/me"), company.token()), 200, "/api/me")
                .andExpect(jsonPath("$.data.roles").value(Matchers.not(Matchers.hasItem("EMPLOYER"))));
        expectError(json(post("/api/offers"), company.token(), """
                {"type":"JOB","categoryId":%d,"title":"Otra","description":"Descripción","responsibilities":"R",
                 "municipality":"Puerto Asís","salaryMin":null,"salaryMax":null,"address":null}""".formatted(category)),
                403, "VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB", "/api/offers");
        // La oferta de empleo queda inactiva y privada, con el motivo; la de servicio no cambia.
        expectError(send(get("/api/offers/" + job), null), 404, "OFFER_NOT_FOUND", "/api/offers/" + job);
        expectOk(send(get("/api/offers/mine?size=100"), company.token()), 200, "/api/offers/mine")
                .andExpect(jsonPath("$.data.content[?(@.id==" + job + ")].status").value(Matchers.hasItem("INACTIVE")))
                .andExpect(jsonPath("$.data.content[?(@.id==" + job + ")].reviewReason")
                        .value(Matchers.hasItem("El NIT resultó falso")))
                .andExpect(jsonPath("$.data.content[?(@.id==" + service + ")].status").value(Matchers.hasItem("ACTIVE")));
        expectError(json(post("/api/applications"), tokenOf(verifiedAccount()), """
                {"offerId":%d}""".formatted(job)), 409, "OFFER_NOT_AVAILABLE", "/api/applications");
        // La postulación abierta se conserva, pero el contacto del postulante deja de estar disponible.
        expectOk(send(get("/api/offers/" + job + "/applications"), company.token()), 200,
                "/api/offers/" + job + "/applications")
                .andExpect(jsonPath("$.data.content[0].status").value("SUBMITTED"))
                .andExpect(jsonPath("$.data.content[0].contactAvailable").value(false));
        expectError(send(get("/api/applications/" + application + "/contact"), company.token()), 403,
                "VERIFIED_COMPANY_REQUIRED", "/api/applications/" + application + "/contact");
    }

    @Test
    void theCompanyGetsANoticeAndTheHistoryRecordsTheRevocationAndEachInactivatedOffer() throws Exception {
        String admin = adminToken();
        Company company = company(admin, "VERIFIED");
        long category = categoryId(admin);
        long first = publish(admin, company, category, "JOB", true);
        long second = publish(admin, company, category, "JOB", true);

        json(patch(revocationPath(company.verificationId())), admin, REASON);

        expectOk(send(get("/api/notifications/mine?size=100"), company.token()), 200, "/api/notifications/mine")
                .andExpect(jsonPath("$.data.content[?(@.action=='COMPANY_VERIFICATION_REVOKED')].targetType")
                        .value(Matchers.hasItem("USER")))
                .andExpect(jsonPath("$.data.content[?(@.action=='COMPANY_VERIFICATION_REVOKED')].targetId")
                        .value(Matchers.hasItem((int) company.accountId())))
                .andExpect(jsonPath("$.data.content[?(@.action=='COMPANY_VERIFICATION_REVOKED')].reason")
                        .value(Matchers.hasItem("El NIT resultó falso")));
        JsonNode history = dataOf(send(get("/api/admin/actions?size=100"), admin)).get("content");
        assertThat(history).anySatisfy(action -> {
            assertThat(action.get("action").asString()).isEqualTo("COMPANY_VERIFICATION_REVOKED");
            assertThat(action.get("targetType").asString()).isEqualTo("USER");
            assertThat(action.get("targetId").asLong()).isEqualTo(company.accountId());
            assertThat(action.get("reason").asString()).isEqualTo("El NIT resultó falso");
        });
        for (long offer : new long[] {first, second}) {
            assertThat(history).anySatisfy(action -> {
                assertThat(action.get("action").asString()).isEqualTo("INACTIVATED");
                assertThat(action.get("targetType").asString()).isEqualTo("OFFER");
                assertThat(action.get("targetId").asLong()).isEqualTo(offer);
            });
        }
    }

    @Test
    void aModeratorCanRevokeToo() throws Exception {
        String admin = adminToken();
        Company company = company(admin, "VERIFIED");

        expectOk(json(patch(revocationPath(company.verificationId())), moderatorToken(), REASON), 200,
                revocationPath(company.verificationId())).andExpect(jsonPath("$.data.status").value("REVOKED"));
    }

    @Test
    void aVerificationThatIsNotCurrentIs409AndNothingChanges() throws Exception {
        String admin = adminToken();
        for (String status : new String[] {"PENDING", "REJECTED", "REVOKED"}) {
            Company company = company(admin, status);
            String path = revocationPath(company.verificationId());

            expectError(json(patch(path), admin, REASON), 409, "VERIFICATION_NOT_REVOCABLE", path);

            assertThat(jdbc.queryForObject("select status from company_verifications where id = ?", String.class,
                    company.verificationId())).isEqualTo(status);
        }
    }

    @Test
    void aBlankOrMissingReasonIs400WithTheFieldAndNothingChanges() throws Exception {
        String admin = adminToken();
        Company company = company(admin, "VERIFIED");
        String path = revocationPath(company.verificationId());

        for (String body : new String[] {"{}", "{\"reason\":\"\"}", "{\"reason\":\"   \"}", "{\"reason\":null}"}) {
            expectError(json(patch(path), admin, body), 400, "VALIDATION_FAILED", path)
                    .andExpect(jsonPath("$.details[?(@.field=='reason')]").isNotEmpty());
        }
        expectError(json(patch(path), admin, "{\"reason\":\"" + "x".repeat(501) + "\"}"), 400, "VALIDATION_FAILED",
                path);

        assertThat(jdbc.queryForObject("select status from company_verifications where id = ?", String.class,
                company.verificationId())).isEqualTo("VERIFIED");
    }

    @Test
    void anUnknownVerificationIs404AndABadIdIs400() throws Exception {
        String admin = adminToken();

        expectError(json(patch(revocationPath(999_999_999L)), admin, REASON), 404, "VERIFICATION_REQUEST_NOT_FOUND",
                revocationPath(999_999_999L));
        expectError(json(patch("/api/admin/company-verifications/abc/revocation"), admin, REASON), 400,
                "INVALID_PARAMETER", "/api/admin/company-verifications/abc/revocation");
    }

    @Test
    void revokingRequiresAnAdministrativeRoleAndASession() throws Exception {
        String admin = adminToken();
        Company company = company(admin, "VERIFIED");
        String path = revocationPath(company.verificationId());

        expectError(json(patch(path), tokenOf(verifiedAccount()), REASON), 403, "ACCESS_DENIED", path);
        expectError(json(patch(path), company.token(), REASON), 403, "ACCESS_DENIED", path);
        expectError(json(patch(path), null, REASON), 401, "UNAUTHENTICATED", path);

        assertThat(jdbc.queryForObject("select status from company_verifications where id = ?", String.class,
                company.verificationId())).isEqualTo("VERIFIED");
    }

    @Test
    void aRevokedCompanyCanApplyAgainAndRecoversTheRoleAndItsOffersByEditingThem() throws Exception {
        String admin = adminToken();
        Company company = company(admin, "VERIFIED");
        long category = categoryId(admin);
        long job = publish(admin, company, category, "JOB", true);
        json(patch(revocationPath(company.verificationId())), admin, REASON);
        String edit = """
                {"type":"JOB","categoryId":%d,"title":"Oferta corregida","description":"Descripción",
                 "responsibilities":"Responsabilidades","municipality":"Puerto Asís","salaryMin":null,
                 "salaryMax":null,"address":null}""".formatted(category);

        // Sin el rol no puede editar la oferta inactiva.
        expectError(json(patch("/api/offers/" + job),
                company.token(), edit), 403, "VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB", "/api/offers/" + job);

        // Vuelve a solicitar con la misma fila y moderación la aprueba.
        expectOk(json(post("/api/me/company-verification"), company.token(), REQUEST), 201,
                "/api/me/company-verification")
                .andExpect(jsonPath("$.data.id").value(company.verificationId()))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.reviewReason").isEmpty());
        json(patch("/api/admin/company-verifications/" + company.verificationId()), admin, """
                {"approved":true,"reason":"Documentos válidos"}""");
        expectOk(send(get("/api/me"), company.token()), 200, "/api/me")
                .andExpect(jsonPath("$.data.roles").value(Matchers.hasItem("EMPLOYER")));

        // Al guardarla de nuevo la oferta vuelve a revisión para que moderación la apruebe.
        expectOk(json(patch("/api/offers/" + job),
                company.token(), edit), 200, "/api/offers/" + job)
                .andExpect(jsonPath("$.data.status").value("PENDING_REVIEW"));
    }

    // ---- listado por estado -------------------------------------------------------------------------------

    @Test
    void theListingReturnsEachStatusAsAPageWithoutPhones() throws Exception {
        String admin = adminToken();
        Company verified = company(admin, "VERIFIED");
        Company pending = company(admin, "PENDING");
        Company rejected = company(admin, "REJECTED");
        Company revoked = company(admin, "REVOKED");
        String path = "/api/admin/company-verifications";

        expectOk(send(get(path + "?status=VERIFIED&size=100"), admin), 200, path)
                .andExpect(jsonPath("$.data.content[?(@.id==" + verified.verificationId() + ")]").isNotEmpty())
                .andExpect(jsonPath("$.data.content[?(@.id==" + pending.verificationId() + ")]").isEmpty())
                .andExpect(jsonPath("$.data.content[?(@.id==" + revoked.verificationId() + ")]").isEmpty())
                .andExpect(jsonPath("$.data.page.size").isNumber())
                .andExpect(jsonPath("$.data.page.number").value(0))
                .andExpect(jsonPath("$.data.page.totalElements").isNumber())
                .andExpect(jsonPath("$.data.page.totalPages").isNumber())
                .andExpect(jsonPath("$.data.content[0].phone").doesNotExist());
        expectOk(send(get(path + "?status=REVOKED&size=100"), admin), 200, path)
                .andExpect(jsonPath("$.data.content[?(@.id==" + revoked.verificationId() + ")]").isNotEmpty());
        expectOk(send(get(path + "?status=rejected&size=100"), admin), 200, path)
                .andExpect(jsonPath("$.data.content[?(@.id==" + rejected.verificationId() + ")]").isNotEmpty());
        expectOk(send(get(path + "?status=PENDING&size=100"), admin), 200, path)
                .andExpect(jsonPath("$.data.content[?(@.id==" + pending.verificationId() + ")]").isNotEmpty());
    }

    @Test
    void withoutAStatusTheListingIsThePendingQueue() throws Exception {
        String admin = adminToken();
        Company pending = company(admin, "PENDING");
        Company verified = company(admin, "VERIFIED");
        String path = "/api/admin/company-verifications";

        expectOk(send(get(path + "?size=100"), admin), 200, path)
                .andExpect(jsonPath("$.data.content[?(@.id==" + pending.verificationId() + ")]").isNotEmpty())
                .andExpect(jsonPath("$.data.content[?(@.id==" + verified.verificationId() + ")]").isEmpty());
    }

    @Test
    void anUnknownStatusOrSortIs400() throws Exception {
        String admin = adminToken();
        String path = "/api/admin/company-verifications";

        expectError(send(get(path + "?status=otro"), admin), 400, "INVALID_PARAMETER", path)
                .andExpect(jsonPath("$.details[?(@.field=='status')]").isNotEmpty());
        expectError(send(get(path + "?sort=companyName,asc"), admin), 400, "INVALID_PARAMETER", path);
        expectError(send(get(path + "?size=0"), admin), 400, "INVALID_PARAMETER", path);
    }

    @Test
    void theListingRequiresAnAdministrativeRoleAndASession() throws Exception {
        String path = "/api/admin/company-verifications";

        expectError(send(get(path), tokenOf(verifiedAccount())), 403, "ACCESS_DENIED", path);
        expectError(send(get(path), null), 401, "UNAUTHENTICATED", path);
    }
}
