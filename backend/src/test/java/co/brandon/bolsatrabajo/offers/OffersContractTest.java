package co.brandon.bolsatrabajo.offers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import co.brandon.bolsatrabajo.ApiContractIntegrationTest;
import tools.jackson.databind.JsonNode;

/** Contrato de ofertas y categorías: éxito, creación, acciones de estado, colecciones paginadas y errores. */
class OffersContractTest extends ApiContractIntegrationTest {
    private static final AtomicInteger NAMES = new AtomicInteger();

    private long newCategory(String admin) throws Exception {
        long id = dataOf(json(post("/api/admin/categories"), admin, """
                {"name":"Categoría contrato %d-%d"}""".formatted(System.nanoTime() % 100_000, NAMES.incrementAndGet())))
                .get("id").asLong();
        categoryIds.add(id);
        return id;
    }

    private String offerBody(long categoryId, String title) {
        return """
                {"type":"JOB","categoryId":%d,"title":"%s","description":"Descripción de la oferta",
                 "responsibilities":"Responsabilidades del cargo","municipality":"Puerto Asís",
                 "salaryMin":1500000,"salaryMax":2000000,"address":null}""".formatted(categoryId, title);
    }

    private JsonNode publish(String token, long categoryId, String title) throws Exception {
        return dataOf(json(post("/api/offers"), token, offerBody(categoryId, title)));
    }

    private void approve(String admin, long offerId) throws Exception {
        json(patch("/api/admin/offers/" + offerId + "/review"), admin, """
                {"approved":true,"reason":"Cumple las reglas"}""");
    }

    // ---- ofertas ------------------------------------------------------------------------------------------

    @Test
    void creatingAnOfferIs201WithTheCreatedOffer() throws Exception {
        String admin = adminToken();
        String token = tokenOf(employerAccount());

        expectOk(json(post("/api/offers"), token, offerBody(newCategory(admin), "Auxiliar de bodega")), 201,
                "/api/offers")
                .andExpect(jsonPath("$.data.id").isNumber())
                .andExpect(jsonPath("$.data.authorId").isNumber())
                .andExpect(jsonPath("$.data.title").value("Auxiliar de bodega"))
                .andExpect(jsonPath("$.data.status").value("PENDING_REVIEW"));
    }

    private String withContactEmail(String body, String email) {
        return body.replace("\"address\":null}", "\"address\":null,\"contactEmail\":\"" + email + "\"}");
    }

    @Test
    void aJobOfferKeepsItsContactEmailInTheCreationDetailAndListings() throws Exception {
        String admin = adminToken();
        String owner = tokenOf(employerAccount());
        long categoryId = newCategory(admin);

        long offerId = dataOf(expectOk(json(post("/api/offers"), owner,
                withContactEmail(offerBody(categoryId, "Con correo"), "rrhh@empresa.co")), 201, "/api/offers")
                .andExpect(jsonPath("$.data.contactEmail").value("rrhh@empresa.co"))).get("id").asLong();
        long withoutEmail = publish(owner, categoryId, "Sin correo").get("id").asLong();
        approve(admin, offerId);
        approve(admin, withoutEmail);

        expectOk(send(get("/api/offers/" + offerId), null), 200, "/api/offers/" + offerId)
                .andExpect(jsonPath("$.data.contactEmail").value("rrhh@empresa.co"));
        expectOk(send(get("/api/offers/" + withoutEmail), null), 200, "/api/offers/" + withoutEmail)
                .andExpect(jsonPath("$.data.contactEmail").value((Object) null));
        JsonNode search = dataOf(send(get("/api/offers?q=Con correo&size=100"), null)).get("content");
        assertThat(search.get(0).has("contactEmail")).isTrue();
        JsonNode mine = dataOf(send(get("/api/offers/mine?size=100"), owner)).get("content");
        assertThat(mine.get(0).has("contactEmail")).isTrue();
    }

    @Test
    void anInvalidContactEmailIs400WithFieldDetails() throws Exception {
        String admin = adminToken();
        String owner = tokenOf(employerAccount());
        long categoryId = newCategory(admin);
        long offerId = publish(owner, categoryId, "Para editar").get("id").asLong();

        expectError(json(post("/api/offers"), owner, withContactEmail(offerBody(categoryId, "Mal correo"), "sin-arroba")),
                400, "VALIDATION_FAILED", "/api/offers")
                .andExpect(jsonPath("$.details[?(@.field=='contactEmail')]").isNotEmpty());
        String path = "/api/offers/" + offerId;
        expectError(json(patch(path), owner, withContactEmail(offerBody(categoryId, "Mal correo"), "sin-arroba")),
                400, "VALIDATION_FAILED", path)
                .andExpect(jsonPath("$.details[?(@.field=='contactEmail')]").isNotEmpty());
    }

    @Test
    void aServiceOfferWithAContactEmailIs400OnCreateAndUpdate() throws Exception {
        String admin = adminToken();
        String owner = tokenOf(employerAccount());
        long categoryId = newCategory(admin);
        String service = offerBody(categoryId, "Plomería").replace("\"JOB\"", "\"SERVICE\"");
        long serviceId = dataOf(json(post("/api/offers"), owner, service)).get("id").asLong();

        expectError(json(post("/api/offers"), owner, withContactEmail(service, "a@b.co")), 400,
                "CONTACT_EMAIL_NOT_ALLOWED", "/api/offers");
        String path = "/api/offers/" + serviceId;
        expectError(json(patch(path), owner, withContactEmail(service, "a@b.co")), 400,
                "CONTACT_EMAIL_NOT_ALLOWED", path);
    }

    @Test
    void aServiceOfferFromAnOrdinaryAccountIs201() throws Exception {
        String admin = adminToken();
        String token = tokenOf(verifiedAccount());
        String body = offerBody(newCategory(admin), "Plomería").replace("\"JOB\"", "\"SERVICE\"");

        expectOk(json(post("/api/offers"), token, body), 201, "/api/offers")
                .andExpect(jsonPath("$.data.type").value("SERVICE"))
                .andExpect(jsonPath("$.data.status").value("PENDING_REVIEW"));
    }

    @Test
    void aJobOfferWithoutTheEmployerRoleIs403OnCreateAndUpdate() throws Exception {
        String admin = adminToken();
        long categoryId = newCategory(admin);
        String token = tokenOf(verifiedAccount());
        String service = offerBody(categoryId, "Plomería").replace("\"JOB\"", "\"SERVICE\"");
        long serviceId = dataOf(json(post("/api/offers"), token, service)).get("id").asLong();

        expectError(json(post("/api/offers"), token, offerBody(categoryId, "Auxiliar")), 403,
                "VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB", "/api/offers");
        String path = "/api/offers/" + serviceId;
        expectError(json(patch(path), token, offerBody(categoryId, "Auxiliar")), 403,
                "VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB", path);
    }

    @Test
    void creationAndOwnListingReturnTheSameFields() throws Exception {
        String admin = adminToken();
        String token = tokenOf(employerAccount());
        JsonNode created = publish(token, newCategory(admin), "Mensajero");

        JsonNode listed = dataOf(send(get("/api/offers/mine"), token)).get("content").get(0);

        assertThat(created.propertyNames()).containsExactlyElementsOf(listed.propertyNames());
        assertThat(created.get("id")).isEqualTo(listed.get("id"));
    }

    @Test
    void anInvalidOfferIs400WithFieldDetailsAndABadSalaryRangeIs400() throws Exception {
        String admin = adminToken();
        String token = tokenOf(employerAccount());

        expectError(json(post("/api/offers"), token, "{}"), 400, "VALIDATION_FAILED", "/api/offers")
                .andExpect(jsonPath("$.details[?(@.field=='title')].code").value("NOT_BLANK"));
        expectError(json(post("/api/offers"), token, offerBody(newCategory(admin), "Salario").replace("2000000",
                "1000000")), 400, "SALARY_RANGE_INVALID", "/api/offers");
    }

    @Test
    void anActiveOfferIsReadableInPublicAndANonexistentOneIs404() throws Exception {
        String admin = adminToken();
        JsonNode offer = publish(tokenOf(employerAccount()), newCategory(admin), "Cocinero");
        approve(admin, offer.get("id").asLong());
        String path = "/api/offers/" + offer.get("id").asLong();

        expectOk(send(get(path), null), 200, path)
                .andExpect(jsonPath("$.data.title").value("Cocinero"))
                .andExpect(jsonPath("$.data.authorId").value(offer.get("authorId").asLong()))
                .andExpect(jsonPath("$.data.authorPhone").doesNotExist())
                .andExpect(jsonPath("$.data.address").doesNotExist());
        expectError(send(get("/api/offers/999999999"), null), 404, "OFFER_NOT_FOUND", "/api/offers/999999999");
    }

    @Test
    void anOfferThatIsNotPublicDoesNotRevealItsAuthor() throws Exception {
        String admin = adminToken();
        JsonNode pending = publish(tokenOf(employerAccount()), newCategory(admin), "Aún sin aprobar");
        String path = "/api/offers/" + pending.get("id").asLong();

        expectError(send(get(path), null), 404, "OFFER_NOT_FOUND", path)
                .andExpect(jsonPath("$.details").isEmpty());
    }

    @Test
    void updatingReturnsTheOfferAndAnotherAccountGets404() throws Exception {
        String admin = adminToken();
        String owner = tokenOf(employerAccount());
        long categoryId = newCategory(admin);
        long offerId = publish(owner, categoryId, "Vendedor").get("id").asLong();
        String path = "/api/offers/" + offerId;

        expectOk(json(patch(path), owner, offerBody(categoryId, "Vendedor senior")), 200, path)
                .andExpect(jsonPath("$.data.title").value("Vendedor senior"));
        expectError(json(patch(path), tokenOf(employerAccount()), offerBody(categoryId, "Ajeno")), 404,
                "OFFER_NOT_FOUND", path);
    }

    @Test
    void closingReturnsTheClosedOfferAndClosingAgainIs409() throws Exception {
        String admin = adminToken();
        String owner = tokenOf(employerAccount());
        long offerId = publish(owner, newCategory(admin), "Panadero").get("id").asLong();
        approve(admin, offerId);
        String path = "/api/offers/" + offerId + "/close";

        expectOk(send(post(path), owner), 200, path).andExpect(jsonPath("$.data.status").value("CLOSED"));
        expectError(send(post(path), owner), 409, "OFFER_STATE_INVALID", path);
    }

    @Test
    void publicSearchIsAPaginatedCollectionWithoutSpringInternals() throws Exception {
        String admin = adminToken();
        JsonNode offer = publish(tokenOf(employerAccount()), newCategory(admin), "Soldador contrato");
        approve(admin, offer.get("id").asLong());

        expectOk(send(get("/api/offers?size=5&q=Soldador contrato"), null), 200, "/api/offers")
                .andExpect(jsonPath("$.data.content[0].id").value(offer.get("id").asLong()))
                .andExpect(jsonPath("$.data.content[0].authorId").value(offer.get("authorId").asLong()))
                .andExpect(jsonPath("$.data.content[0].authorPhone").doesNotExist())
                .andExpect(jsonPath("$.data.page.size").value(5))
                .andExpect(jsonPath("$.data.page.totalElements").value(1))
                .andExpect(jsonPath("$.data.pageable").doesNotExist())
                .andExpect(jsonPath("$.data.sort").doesNotExist())
                .andExpect(jsonPath("$.data.first").doesNotExist());
    }

    @Test
    void publicSearchWithNoResultsIsAnEmptyPageWith200() throws Exception {
        expectOk(send(get("/api/offers?q=sin-resultados-" + System.nanoTime()), null), 200, "/api/offers")
                .andExpect(jsonPath("$.data.content").isEmpty())
                .andExpect(jsonPath("$.data.page.totalElements").value(0));
    }

    @Test
    void invalidPaginationAndUnknownSortAreRejectedWith400() throws Exception {
        expectError(send(get("/api/offers?size=0"), null), 400, "INVALID_PARAMETER", "/api/offers");
        expectError(send(get("/api/offers?sort=zzz"), null), 400, "INVALID_PARAMETER", "/api/offers");
    }

    @Test
    void ownOffersArePaginatedNewestFirst() throws Exception {
        String admin = adminToken();
        String owner = tokenOf(employerAccount());
        long categoryId = newCategory(admin);
        long first = publish(owner, categoryId, "Primera").get("id").asLong();
        long second = publish(owner, categoryId, "Segunda").get("id").asLong();

        expectOk(send(get("/api/offers/mine?size=1"), owner), 200, "/api/offers/mine")
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(second))
                .andExpect(jsonPath("$.data.page.totalElements").value(2))
                .andExpect(jsonPath("$.data.page.totalPages").value(2));
        expectOk(send(get("/api/offers/mine?size=1&page=1"), owner), 200, "/api/offers/mine")
                .andExpect(jsonPath("$.data.content[0].id").value(first));
        expectError(send(get("/api/offers/mine?sort=authorPhone"), owner), 400, "INVALID_PARAMETER",
                "/api/offers/mine");
    }

    // ---- revisión de ofertas ------------------------------------------------------------------------------

    @Test
    void reviewReturnsTheReviewedOffer() throws Exception {
        String admin = adminToken();
        long offerId = publish(tokenOf(employerAccount()), newCategory(admin), "Revisar").get("id").asLong();

        String path = "/api/admin/offers/" + offerId + "/review";
        expectOk(json(patch(path), admin, """
                {"approved":false,"reason":"Falta información"}"""), 200, path)
                .andExpect(jsonPath("$.data.id").value(offerId))
                .andExpect(jsonPath("$.data.status").value("REJECTED"))
                .andExpect(jsonPath("$.data.reviewReason").value("Falta información"));
        expectError(json(patch(path), admin, """
                {"approved":true,"reason":"Otra vez"}"""), 409, "OFFER_STATE_INVALID", path);
    }

    @Test
    void reviewingWithoutAReasonOrAMissingOfferFails() throws Exception {
        String admin = adminToken();
        long offerId = publish(tokenOf(employerAccount()), newCategory(admin), "Sin motivo").get("id").asLong();

        expectError(json(patch("/api/admin/offers/" + offerId + "/review"), admin, """
                {"approved":true}"""), 400, "REASON_REQUIRED", "/api/admin/offers/" + offerId + "/review");
        expectError(json(patch("/api/admin/offers/999999999/review"), admin, """
                {"approved":true,"reason":"x"}"""), 404, "OFFER_NOT_FOUND", "/api/admin/offers/999999999/review");
    }

    // ---- listado administrativo de ofertas ----------------------------------------------------------------

    private List<Long> listedIds(String token, String query) throws Exception {
        JsonNode content = dataOf(send(get("/api/admin/offers" + query), token)).get("content");
        List<Long> ids = new ArrayList<>();
        content.forEach(item -> ids.add(item.get("id").asLong()));
        return ids;
    }

    @Test
    void theAdminListingDefaultsToThePendingQueueOldestFirst() throws Exception {
        String admin = adminToken();
        String owner = tokenOf(employerAccount());
        long categoryId = newCategory(admin);
        long first = publish(owner, categoryId, "Pendiente uno").get("id").asLong();
        long second = publish(owner, categoryId, "Pendiente dos").get("id").asLong();
        long active = activeOffer(admin, owner, "JOB", "Ya activa");

        expectOk(send(get("/api/admin/offers?size=100"), admin), 200, "/api/admin/offers")
                .andExpect(jsonPath("$.data.content[?(@.id==" + first + ")].status").value("PENDING_REVIEW"))
                .andExpect(jsonPath("$.data.content[?(@.status!='PENDING_REVIEW')]").isEmpty())
                .andExpect(jsonPath("$.data.page.size").value(100))
                .andExpect(jsonPath("$.data.page.totalElements").isNumber())
                .andExpect(jsonPath("$.data.pageable").doesNotExist());
        List<Long> ids = listedIds(admin, "?size=100");
        assertThat(ids).contains(first, second).doesNotContain(active);
        assertThat(ids.indexOf(first)).isLessThan(ids.indexOf(second));
    }

    @Test
    void theAdminListingFiltersByStatusAndOrdersOnRequest() throws Exception {
        String admin = adminToken();
        String owner = tokenOf(employerAccount());
        long pending = publish(owner, newCategory(admin), "Sigue pendiente").get("id").asLong();
        long older = activeOffer(admin, owner, "JOB", "Activa antigua");
        long newer = activeOffer(admin, owner, "JOB", "Activa reciente");

        expectOk(send(get("/api/admin/offers?status=ACTIVE&size=100"), admin), 200, "/api/admin/offers")
                .andExpect(jsonPath("$.data.content[?(@.id==" + older + ")].status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.content[?(@.id==" + older + ")].authorName").isNotEmpty())
                .andExpect(jsonPath("$.data.content[?(@.id==" + older + ")].description").isNotEmpty());
        List<Long> ascending = listedIds(admin, "?status=ACTIVE&size=100");
        List<Long> descending = listedIds(admin, "?status=ACTIVE&sort=createdAt,desc&size=100");
        assertThat(ascending).contains(older, newer).doesNotContain(pending);
        assertThat(ascending.indexOf(older)).isLessThan(ascending.indexOf(newer));
        assertThat(descending.indexOf(newer)).isLessThan(descending.indexOf(older));
    }

    @Test
    void anAdminListingOfAStatusWithoutOffersIsAnEmptyPage() throws Exception {
        expectOk(send(get("/api/admin/offers?status=WITHDRAWN"), adminToken()), 200, "/api/admin/offers")
                .andExpect(jsonPath("$.data.content").isEmpty())
                .andExpect(jsonPath("$.data.page.totalElements").value(0));
    }

    @Test
    void theAdminListingRejectsAnUnknownStatusSortOrPagination() throws Exception {
        String admin = adminToken();

        expectError(send(get("/api/admin/offers?status=ZZZ"), admin), 400, "INVALID_PARAMETER", "/api/admin/offers")
                .andExpect(jsonPath("$.details[0].field").value("status"));
        expectError(send(get("/api/admin/offers?sort=title"), admin), 400, "INVALID_PARAMETER", "/api/admin/offers");
        expectError(send(get("/api/admin/offers?sort=zzz,desc"), admin), 400, "INVALID_PARAMETER", "/api/admin/offers");
        expectError(send(get("/api/admin/offers?size=0"), admin), 400, "INVALID_PARAMETER", "/api/admin/offers")
                .andExpect(jsonPath("$.details[0].field").value("size"));
        expectError(send(get("/api/admin/offers?page=-1"), admin), 400, "INVALID_PARAMETER", "/api/admin/offers")
                .andExpect(jsonPath("$.details[0].field").value("page"));
    }

    @Test
    void theAdminListingRequiresASessionAndAnAdministrativeRole() throws Exception {
        expectError(send(get("/api/admin/offers"), null), 401, "UNAUTHENTICATED", "/api/admin/offers");
        expectError(send(get("/api/admin/offers"), tokenOf(employerAccount())), 403, "ACCESS_DENIED",
                "/api/admin/offers");
        expectOk(send(get("/api/admin/offers"), moderatorToken()), 200, "/api/admin/offers");
        expectOk(send(get("/api/admin/offers"), adminToken()), 200, "/api/admin/offers");
    }

    // ---- categorías ---------------------------------------------------------------------------------------

    @Test
    void creatingACategoryIs201AndADuplicateIs409() throws Exception {
        String admin = adminToken();
        String name = "Categoría única " + System.nanoTime() % 1_000_000;

        var created = json(post("/api/admin/categories"), admin, """
                {"name":"%s"}""".formatted(name));
        expectOk(created, 201, "/api/admin/categories")
                .andExpect(jsonPath("$.data.name").value(name))
                .andExpect(jsonPath("$.data.active").value(true));
        categoryIds.add(dataOf(created).get("id").asLong());

        expectError(json(post("/api/admin/categories"), admin, """
                {"name":"%s"}""".formatted(name)), 409, "CATEGORY_ALREADY_EXISTS", "/api/admin/categories");
    }

    @Test
    void renamingAndDeactivatingReturnTheCategory() throws Exception {
        String admin = adminToken();
        long id = newCategory(admin);
        String rename = "/api/admin/categories/" + id;
        String deactivate = rename + "/deactivate";

        expectOk(json(patch(rename), admin, """
                {"name":"Renombrada %d"}""".formatted(id)), 200, rename)
                .andExpect(jsonPath("$.data.id").value(id));
        expectOk(send(patch(deactivate), admin), 200, deactivate)
                .andExpect(jsonPath("$.data.id").value(id))
                .andExpect(jsonPath("$.data.active").value(false));
        expectError(send(patch("/api/admin/categories/999999999/deactivate"), admin), 404, "CATEGORY_NOT_FOUND",
                "/api/admin/categories/999999999/deactivate");
    }

    @Test
    void publicCategoriesArePaginatedAndSizeOneHundredReturnsThemAll() throws Exception {
        String admin = adminToken();
        long id = newCategory(admin);

        expectOk(send(get("/api/categories?size=100&sort=name,desc"), null), 200, "/api/categories")
                .andExpect(jsonPath("$.data.content[?(@.id==" + id + ")]").isNotEmpty())
                .andExpect(jsonPath("$.data.page.size").value(100))
                .andExpect(jsonPath("$.data.pageable").doesNotExist());
        expectError(send(get("/api/categories?sort=zzz"), null), 400, "INVALID_PARAMETER", "/api/categories");
    }

    @Test
    void adminCategoriesArePaginatedAndRestrictedToAdministrators() throws Exception {
        expectOk(send(get("/api/admin/categories?size=2"), adminToken()), 200, "/api/admin/categories")
                .andExpect(jsonPath("$.data.content").isArray())
                .andExpect(jsonPath("$.data.page.size").value(2));
        expectError(send(get("/api/admin/categories"), tokenOf(employerAccount())), 403, "ACCESS_DENIED",
                "/api/admin/categories");
    }

    // ---- cierre de oferta ---------------------------------------------------------------------------------

    @Test
    void closingReturnsTheClosedOfferWithTheFullEnvelope() throws Exception {
        String admin = adminToken();
        String owner = tokenOf(employerAccount());
        long offerId = activeOffer(admin, owner, "JOB", "Cierre con sobre");
        String path = "/api/offers/" + offerId + "/close";

        expectOk(send(post(path), owner), 200, path)
                .andExpect(jsonPath("$.data.id").value(offerId))
                .andExpect(jsonPath("$.data.status").value("CLOSED"))
                .andExpect(jsonPath("$.details").isEmpty());
        expectError(send(get("/api/offers/" + offerId), null), 404, "OFFER_NOT_FOUND", "/api/offers/" + offerId);
    }

    @Test
    void closingWithoutASessionIs401() throws Exception {
        String admin = adminToken();
        long offerId = activeOffer(admin, tokenOf(employerAccount()), "JOB", "Cierre sin sesión");
        String path = "/api/offers/" + offerId + "/close";

        expectError(send(post(path), null), 401, "UNAUTHENTICATED", path);
    }

    @Test
    void closingAnotherAuthorsOrAMissingOfferIs404() throws Exception {
        String admin = adminToken();
        long offerId = activeOffer(admin, tokenOf(employerAccount()), "JOB", "Oferta ajena");
        String stranger = tokenOf(verifiedAccount());

        expectError(send(post("/api/offers/" + offerId + "/close"), stranger), 404, "OFFER_NOT_FOUND",
                "/api/offers/" + offerId + "/close");
        expectError(send(post("/api/offers/999999999/close"), stranger), 404, "OFFER_NOT_FOUND",
                "/api/offers/999999999/close");
    }

    @Test
    void closingAnOfferThatIsNotActiveIs409() throws Exception {
        String admin = adminToken();
        String owner = tokenOf(employerAccount());
        long pending = publish(owner, newCategory(admin), "Pendiente de cierre").get("id").asLong();
        String path = "/api/offers/" + pending + "/close";

        expectError(send(post(path), owner), 409, "OFFER_STATE_INVALID", path);
    }

    @Test
    void closingWithANonNumericIdIs400() throws Exception {
        expectError(send(post("/api/offers/abc/close"), tokenOf(verifiedAccount())), 400, "INVALID_PARAMETER",
                "/api/offers/abc/close");
    }

    // ---- contacto de ofertas de servicio ------------------------------------------------------------------

    // ---- oferta enviada a revisión por reportes -----------------------------------------------------------

    private void reportOffer(long offerId, String category) throws Exception {
        expectOk(json(post("/api/reports"), tokenOf(verifiedAccount()), """
                {"targetType":"OFFER","targetId":%d,"category":"%s"}""".formatted(offerId, category)), 201,
                "/api/reports");
    }

    @Test
    void anOfferThatReachesTheReportThresholdLeavesThePublicViewAndShowsAsReported() throws Exception {
        String admin = adminToken();
        String owner = tokenOf(employerAccount());
        long offerId = activeOffer(admin, owner, "JOB", "Reportada por tres");
        String path = "/api/offers/" + offerId;

        reportOffer(offerId, "SPAM");
        reportOffer(offerId, "SCAM");
        expectOk(send(get(path), null), 200, path);
        reportOffer(offerId, "FALSE_INFORMATION");

        expectError(send(get(path), null), 404, "OFFER_NOT_FOUND", path);
        expectOk(send(get("/api/offers?size=100&q=Reportada por tres"), null), 200, "/api/offers")
                .andExpect(jsonPath("$.data.content.length()").value(0));
        expectOk(send(get("/api/offers/mine?size=100"), owner), 200, "/api/offers/mine")
                .andExpect(jsonPath("$.data.content[?(@.id==" + offerId + ")].status").value("PENDING_REVIEW"))
                .andExpect(jsonPath("$.data.content[?(@.id==" + offerId + ")].reportedForReview").value(true))
                .andExpect(jsonPath("$.data.content[?(@.id==" + offerId + ")].reviewReason")
                        .value(org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.containsString("3 reportes"))));
        expectOk(send(get("/api/admin/offers?status=PENDING_REVIEW&sort=createdAt,desc&size=100"), admin), 200,
                "/api/admin/offers")
                .andExpect(jsonPath("$.data.content[?(@.id==" + offerId + ")].reportedForReview").value(true));
        expectError(json(post("/api/applications"), tokenOf(verifiedAccount()), """
                {"offerId":%d}""".formatted(offerId)), 409, "OFFER_NOT_AVAILABLE", "/api/applications");
        expectOk(send(get("/api/admin/actions?size=100"), admin), 200, "/api/admin/actions")
                .andExpect(jsonPath("$.data.content[?(@.action=='SENT_TO_REVIEW' && @.targetId==" + offerId + ")]",
                        org.hamcrest.Matchers.hasSize(1)))
                .andExpect(jsonPath("$.data.content[?(@.action=='SENT_TO_REVIEW' && @.targetId==" + offerId
                        + ")].actorId").value("SYSTEM"));
    }

    @Test
    void reportingAnOfferBelowTheThresholdOrAfterItWasSentDoesNotRepeatTheEffect() throws Exception {
        String admin = adminToken();
        String owner = tokenOf(employerAccount());
        long offerId = activeOffer(admin, owner, "JOB", "Reportada dos veces");

        reportOffer(offerId, "SPAM");
        reportOffer(offerId, "SCAM");
        expectOk(send(get("/api/offers/mine?size=100"), owner), 200, "/api/offers/mine")
                .andExpect(jsonPath("$.data.content[?(@.id==" + offerId + ")].reportedForReview").value(false));
        reportOffer(offerId, "SPAM");
        reportOffer(offerId, "SPAM");

        expectOk(send(get("/api/admin/actions?size=100"), admin), 200, "/api/admin/actions")
                .andExpect(jsonPath("$.data.content[?(@.action=='SENT_TO_REVIEW' && @.targetId==" + offerId + ")]",
                        org.hamcrest.Matchers.hasSize(1)));
    }

    @Test
    void approvingAReportedOfferClearsTheMarkAndMakesItPublicAgain() throws Exception {
        String admin = adminToken();
        String owner = tokenOf(employerAccount());
        long offerId = activeOffer(admin, owner, "JOB", "Reportada y aprobada");
        reportOffer(offerId, "SPAM");
        reportOffer(offerId, "SPAM");
        reportOffer(offerId, "SPAM");

        approve(admin, offerId);

        expectOk(send(get("/api/offers/" + offerId), null), 200, "/api/offers/" + offerId);
        expectOk(send(get("/api/offers/mine?size=100"), owner), 200, "/api/offers/mine")
                .andExpect(jsonPath("$.data.content[?(@.id==" + offerId + ")].reportedForReview").value(false))
                .andExpect(jsonPath("$.data.content[?(@.id==" + offerId + ")].status").value("ACTIVE"));
    }

    /** Publica y aprueba una oferta del tipo dado y devuelve su id. */
    private long activeOffer(String admin, String authorToken, String type, String title) throws Exception {
        String body = offerBody(newCategory(admin), title).replace("\"JOB\"", "\"" + type + "\"");
        long id = dataOf(json(post("/api/offers"), authorToken, body)).get("id").asLong();
        approve(admin, id);
        return id;
    }

    private long reveals(String phone) {
        return jdbc.queryForObject("select count(*) from offer_contact_reveals where viewer_id = "
                + "(select id from user_accounts where phone = ?)", Long.class, phone);
    }

    @Test
    void aVerifiedAccountGetsTheContactOfAnActiveServiceAndItIsRecorded() throws Exception {
        String admin = adminToken();
        String authorPhone = verifiedAccount();
        long offerId = activeOffer(admin, tokenOf(authorPhone), "SERVICE", "Plomería a domicilio");
        String viewerPhone = verifiedAccount();
        String path = "/api/offers/" + offerId + "/contact";

        expectOk(send(get(path), tokenOf(viewerPhone)), 200, path)
                .andExpect(jsonPath("$.data.phone").value(authorPhone))
                .andExpect(jsonPath("$.data.whatsappUrl").value(org.hamcrest.Matchers.startsWith(
                        "https://wa.me/" + authorPhone.substring(1) + "?text=")))
                .andExpect(jsonPath("$.details").isEmpty());
        assertThat(reveals(viewerPhone)).isEqualTo(1);
    }

    @Test
    void theContactIsNotInThePublicDetailNorInTheListings() throws Exception {
        String admin = adminToken();
        String authorPhone = verifiedAccount();
        long offerId = activeOffer(admin, tokenOf(authorPhone), "SERVICE", "Electricista");

        String detail = send(get("/api/offers/" + offerId), null).andReturn().getResponse().getContentAsString();
        String listing = send(get("/api/offers?q=Electricista&size=100"), null).andReturn().getResponse()
                .getContentAsString();

        for (String body : new String[] {detail, listing}) {
            assertThat(body).contains("Electricista").doesNotContain("whatsappUrl").doesNotContain("\"phone\"")
                    .doesNotContain(authorPhone.substring(1));
        }
    }

    @Test
    void theContactWithoutASessionIs401() throws Exception {
        String admin = adminToken();
        long offerId = activeOffer(admin, tokenOf(verifiedAccount()), "SERVICE", "Pintura");
        String path = "/api/offers/" + offerId + "/contact";

        expectError(send(get(path), null), 401, "UNAUTHENTICATED", path);
    }

    @Test
    void anAccountWithoutAVerifiedPhoneIs403AndNothingIsRecorded() throws Exception {
        String admin = adminToken();
        long offerId = activeOffer(admin, tokenOf(verifiedAccount()), "SERVICE", "Albañilería");
        String viewerPhone = verifiedAccount();
        String token = tokenOf(viewerPhone);
        jdbc.update("update user_accounts set phone_verified = false where phone = ?", viewerPhone);
        String path = "/api/offers/" + offerId + "/contact";

        expectError(send(get(path), token), 403, "VERIFIED_ACCOUNT_REQUIRED", path);
        assertThat(reveals(viewerPhone)).isZero();
    }

    @Test
    void aMissingPendingOrSuspendedAuthorOfferIs404() throws Exception {
        String admin = adminToken();
        String viewer = tokenOf(verifiedAccount());
        String authorPhone = verifiedAccount();
        String author = tokenOf(authorPhone);
        long pending = dataOf(json(post("/api/offers"), author,
                offerBody(newCategory(admin), "Pendiente").replace("\"JOB\"", "\"SERVICE\""))).get("id").asLong();
        long suspended = activeOffer(admin, author, "SERVICE", "Autor suspendido");
        jdbc.update("update user_accounts set status = 'SUSPENDED' where phone = ?", authorPhone);

        for (long id : new long[] {999_999_999L, pending, suspended}) {
            expectError(send(get("/api/offers/" + id + "/contact"), viewer), 404, "OFFER_NOT_FOUND",
                    "/api/offers/" + id + "/contact");
        }
    }

    @Test
    void aJobOfferHasNoContactEndpointResult() throws Exception {
        String admin = adminToken();
        long jobId = activeOffer(admin, tokenOf(employerAccount()), "JOB", "Auxiliar de bodega");
        String path = "/api/offers/" + jobId + "/contact";

        expectError(send(get(path), tokenOf(verifiedAccount())), 409, "OFFER_CONTACT_NOT_AVAILABLE", path);
    }

    @Test
    void theAuthorConsultingTheirOwnServiceIs409AndNothingIsRecorded() throws Exception {
        String admin = adminToken();
        String authorPhone = verifiedAccount();
        String author = tokenOf(authorPhone);
        long offerId = activeOffer(admin, author, "SERVICE", "Mi servicio");
        String path = "/api/offers/" + offerId + "/contact";

        expectError(send(get(path), author), 409, "CANNOT_CONTACT_OWN_OFFER", path);
        assertThat(reveals(authorPhone)).isZero();
    }

    @Test
    void aNonNumericOfferIdIs400() throws Exception {
        expectError(send(get("/api/offers/abc/contact"), tokenOf(verifiedAccount())), 400, "INVALID_PARAMETER",
                "/api/offers/abc/contact");
    }

    // ---- ofertas inactivadas por la revocación de la verificación de la empresa ---------------------------

    @Test
    void anInactiveJobOfferIsEditableOnlyWithTheEmployerRoleAndGoesBackToReview() throws Exception {
        String admin = adminToken();
        long category = newCategory(admin);
        String phone = employerAccount();
        String token = tokenOf(phone);
        long offer = publish(token, category, "Oferta a inactivar").get("id").asLong();
        approve(admin, offer);
        jdbc.update("update job_offers set status = 'INACTIVE', review_reason = 'Se revocó la verificación' where id = ?",
                offer);
        jdbc.update("delete from account_roles where role = 'EMPLOYER' and account_id = "
                + "(select id from user_accounts where phone = ?)", phone);

        // Sin el rol de empresa no puede guardarla y la oferta no cambia.
        expectError(json(patch("/api/offers/" + offer), token, offerBody(category, "Oferta corregida")), 403,
                "VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB", "/api/offers/" + offer);
        assertThat(jdbc.queryForObject("select status from job_offers where id = ?", String.class, offer))
                .isEqualTo("INACTIVE");

        // Con el rol de nuevo, guardarla la devuelve a revisión.
        jdbc.update("insert into account_roles (account_id, role) select id, 'EMPLOYER' from user_accounts where phone = ?",
                phone);
        expectOk(json(patch("/api/offers/" + offer), token, offerBody(category, "Oferta corregida")), 200,
                "/api/offers/" + offer)
                .andExpect(jsonPath("$.data.status").value("PENDING_REVIEW"))
                .andExpect(jsonPath("$.data.title").value("Oferta corregida"));
    }
}
