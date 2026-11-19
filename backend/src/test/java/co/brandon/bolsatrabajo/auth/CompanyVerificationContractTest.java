package co.brandon.bolsatrabajo.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import co.brandon.bolsatrabajo.ApiContractIntegrationTest;
import tools.jackson.databind.JsonNode;

/** Contrato de la verificación de empresa y de la administración de cuentas: éxito, paginación y errores. */
class CompanyVerificationContractTest extends ApiContractIntegrationTest {
    private static final String REQUEST = """
            {"companyName":"Ferretería El Puente","taxId":"900123456","checkDigit":"7"}""";

    private static String body(String taxId, String checkDigit) {
        return "{\"companyName\":\"Ferretería El Puente\",\"taxId\":" + taxId + ",\"checkDigit\":" + checkDigit + "}";
    }

    private ResultActions requestVerification(String token) throws Exception {
        return json(post("/api/me/company-verification"), token, REQUEST);
    }

    @Test
    void requestingVerificationIs201WithTheCreatedRequest() throws Exception {
        String token = tokenOf(verifiedAccount());

        expectOk(requestVerification(token), 201, "/api/me/company-verification")
                .andExpect(jsonPath("$.data.id").isNumber())
                .andExpect(jsonPath("$.data.accountId").isNumber())
                .andExpect(jsonPath("$.data.companyName").value("Ferretería El Puente"))
                .andExpect(jsonPath("$.data.taxId").value("900123456"))
                .andExpect(jsonPath("$.data.checkDigit").value("7"))
                .andExpect(jsonPath("$.data.status").value("PENDING"));
    }

    @Test
    void aTaxIdWithSeparatorsOrOutOfRangeIs400() throws Exception {
        String token = tokenOf(verifiedAccount());

        for (String taxId : new String[] {"\"900.123.456\"", "\"900123456-7\"", "\"9001 23456\"", "\"ABC123456\"",
                "\"1234\"", "\"1234567890123456\""}) {
            expectError(json(post("/api/me/company-verification"), token, body(taxId, "\"7\"")), 400,
                    "VALIDATION_FAILED", "/api/me/company-verification")
                    .andExpect(jsonPath("$.details[?(@.field=='taxId')]").isNotEmpty());
        }
    }

    @Test
    void aMissingOrInvalidCheckDigitIs400() throws Exception {
        String token = tokenOf(verifiedAccount());

        for (String checkDigit : new String[] {"null", "\"\"", "\"77\"", "\"A\"", "\"-\""}) {
            expectError(json(post("/api/me/company-verification"), token, body("\"900123456\"", checkDigit)), 400,
                    "VALIDATION_FAILED", "/api/me/company-verification")
                    .andExpect(jsonPath("$.details[?(@.field=='checkDigit')]").isNotEmpty());
        }
    }

    @Test
    void aRejectedRequestCanBeResubmittedWithANewNumberAndCheckDigit() throws Exception {
        String token = tokenOf(verifiedAccount());
        long id = dataOf(requestVerification(token)).get("id").asLong();
        expectOk(json(patch("/api/admin/company-verifications/" + id), adminToken(), """
                {"approved":false,"reason":"NIT no coincide"}"""), 200, "/api/admin/company-verifications/" + id)
                .andExpect(jsonPath("$.data.checkDigit").value("7"));

        expectOk(json(post("/api/me/company-verification"), token, body("\"800654321\"", "\"2\"")), 201,
                "/api/me/company-verification")
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.taxId").value("800654321"))
                .andExpect(jsonPath("$.data.checkDigit").value("2"));
    }

    @Test
    void requestingWithoutASessionIs401() throws Exception {
        expectError(json(post("/api/me/company-verification"), null, REQUEST), 401, "UNAUTHENTICATED",
                "/api/me/company-verification");
    }

    @Test
    void creationAndReadReturnTheSameFields() throws Exception {
        String token = tokenOf(verifiedAccount());

        JsonNode created = dataOf(requestVerification(token));
        JsonNode read = dataOf(send(get("/api/me/company-verification"), token));

        org.assertj.core.api.Assertions.assertThat(created.propertyNames()).containsExactlyElementsOf(read.propertyNames());
        org.assertj.core.api.Assertions.assertThat(created.get("id")).isEqualTo(read.get("id"));
        org.assertj.core.api.Assertions.assertThat(created.get("status")).isEqualTo(read.get("status"));
    }

    @Test
    void anActiveRequestIsRejectedWith409() throws Exception {
        String token = tokenOf(verifiedAccount());
        requestVerification(token);

        expectError(requestVerification(token), 409, "VERIFICATION_REQUEST_ACTIVE", "/api/me/company-verification");
    }

    @Test
    void anInvalidRequestIs400WithFieldDetails() throws Exception {
        String token = tokenOf(verifiedAccount());

        expectError(json(post("/api/me/company-verification"), token, "{}"), 400, "VALIDATION_FAILED",
                "/api/me/company-verification")
                .andExpect(jsonPath("$.details[?(@.field=='companyName')].code").value("NOT_BLANK"));
    }

    @Test
    void readingWithoutARequestIs404() throws Exception {
        expectError(send(get("/api/me/company-verification"), tokenOf(verifiedAccount())), 404,
                "VERIFICATION_REQUEST_NOT_FOUND", "/api/me/company-verification");
    }

    @Test
    void pendingQueueIsAPaginatedCollection() throws Exception {
        String admin = adminToken();
        requestVerification(tokenOf(verifiedAccount()));

        expectOk(send(get("/api/admin/company-verifications/pending?page=0&size=5"), admin), 200,
                "/api/admin/company-verifications/pending")
                .andExpect(jsonPath("$.data.content").isArray())
                .andExpect(jsonPath("$.data.content[0].status").value("PENDING"))
                .andExpect(jsonPath("$.data.page.size").value(5))
                .andExpect(jsonPath("$.data.page.number").value(0))
                .andExpect(jsonPath("$.data.page.totalElements").isNumber())
                .andExpect(jsonPath("$.data.page.totalPages").isNumber())
                .andExpect(jsonPath("$.data.pageable").doesNotExist())
                .andExpect(jsonPath("$.data.empty").doesNotExist());
    }

    @Test
    void theQueueShowsTheRequesterNameAndNoContactData() throws Exception {
        String phone = verifiedAccount();
        JsonNode created = dataOf(requestVerification(tokenOf(phone)));
        org.assertj.core.api.Assertions.assertThat(created.get("requesterName").asString()).isEqualTo("Ana Torres");

        String body = send(get("/api/admin/company-verifications/pending?size=100"), adminToken()).andReturn()
                .getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        JsonNode mine = null;
        for (JsonNode item : objectMapper.readTree(body).get("data").get("content")) {
            if (item.get("id").asLong() == created.get("id").asLong()) {
                mine = item;
            }
        }
        org.assertj.core.api.Assertions.assertThat(mine).isNotNull();
        org.assertj.core.api.Assertions.assertThat(mine.get("requesterName").asString()).isEqualTo("Ana Torres");
        org.assertj.core.api.Assertions.assertThat(mine.propertyNames()).containsExactlyInAnyOrder("id", "accountId",
                "requesterName", "companyName", "taxId", "checkDigit", "status", "reviewReason", "submittedAt", "reviewedAt",
                "reviewedBy");
        org.assertj.core.api.Assertions.assertThat(body).doesNotContain(phone);
    }

    @Test
    void theQueueRequiresASessionAndAnAdministrativeRole() throws Exception {
        expectError(send(get("/api/admin/company-verifications/pending"), null), 401, "UNAUTHENTICATED",
                "/api/admin/company-verifications/pending");
        expectError(send(get("/api/admin/company-verifications/pending"), tokenOf(verifiedAccount())), 403,
                "ACCESS_DENIED", "/api/admin/company-verifications/pending");
    }

    @Test
    void aPageBeyondTheLastIsAnEmptyContentWith200() throws Exception {
        expectOk(send(get("/api/admin/company-verifications/pending?page=9999"), adminToken()), 200,
                "/api/admin/company-verifications/pending")
                .andExpect(jsonPath("$.data.content").isEmpty());
    }

    @Test
    void unknownSortOnTheQueueIs400() throws Exception {
        expectError(send(get("/api/admin/company-verifications/pending?sort=zzz"), adminToken()), 400,
                "INVALID_PARAMETER", "/api/admin/company-verifications/pending")
                .andExpect(jsonPath("$.details[0].field").value("sort"));
    }

    @Test
    void reviewingReturnsTheUpdatedRequestAndASecondReviewIs409() throws Exception {
        String admin = adminToken();
        JsonNode created = dataOf(requestVerification(tokenOf(verifiedAccount())));
        String path = "/api/admin/company-verifications/" + created.get("id").asLong();

        expectOk(json(patch(path), admin, """
                {"approved":true,"reason":"Documentos válidos"}"""), 200, path)
                .andExpect(jsonPath("$.data.id").value(created.get("id").asLong()))
                .andExpect(jsonPath("$.data.status").value("VERIFIED"))
                .andExpect(jsonPath("$.data.reviewReason").value("Documentos válidos"));

        expectError(json(patch(path), admin, """
                {"approved":true}"""), 409, "VERIFICATION_REQUEST_NOT_PENDING", path);
    }

    @Test
    void rejectingWithoutAReasonIs400() throws Exception {
        String admin = adminToken();
        JsonNode created = dataOf(requestVerification(tokenOf(verifiedAccount())));
        String path = "/api/admin/company-verifications/" + created.get("id").asLong();

        expectError(json(patch(path), admin, """
                {"approved":false}"""), 400, "REJECTION_REASON_REQUIRED", path);
    }

    @Test
    void reviewingAMissingRequestIs404() throws Exception {
        expectError(json(patch("/api/admin/company-verifications/999999999"), adminToken(), """
                {"approved":true}"""), 404, "VERIFICATION_REQUEST_NOT_FOUND",
                "/api/admin/company-verifications/999999999");
    }

    @Test
    void adminAccountsAreAPaginatedCollectionWithRolesAsText() throws Exception {
        String admin = adminToken();

        expectOk(send(get("/api/admin/accounts?size=3"), admin), 200, "/api/admin/accounts")
                .andExpect(jsonPath("$.data.content").isArray())
                .andExpect(jsonPath("$.data.content[0].id").isNumber())
                .andExpect(jsonPath("$.data.content[0].roles").isArray())
                .andExpect(jsonPath("$.data.content[0].roles[0]").isString())
                .andExpect(jsonPath("$.data.page.size").value(3))
                .andExpect(jsonPath("$.data.pageable").doesNotExist());
    }

    @Test
    void adminAccountsRejectAnUnknownSortAndAnInvalidSize() throws Exception {
        String admin = adminToken();

        expectError(send(get("/api/admin/accounts?sort=password"), admin), 400, "INVALID_PARAMETER",
                "/api/admin/accounts");
        expectError(send(get("/api/admin/accounts?size=0"), admin), 400, "INVALID_PARAMETER",
                "/api/admin/accounts");
    }

    @Test
    void adminAccountsRequireAnAdministrativeRole() throws Exception {
        expectError(send(get("/api/admin/accounts"), tokenOf(verifiedAccount())), 403, "ACCESS_DENIED",
                "/api/admin/accounts");
    }
}
