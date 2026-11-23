package co.brandon.bolsatrabajo.moderation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import org.junit.jupiter.api.Test;

import co.brandon.bolsatrabajo.ApiContractIntegrationTest;
import tools.jackson.databind.JsonNode;

/** Contrato de reportes, apelaciones y moderación: éxito, creación, acciones de estado, paginación y tipos. */
class ModerationContractTest extends ApiContractIntegrationTest {
    private static final String REASON = """
            {"reason":"Motivo de la decisión"}""";

    private record Offer(long id, String owner, String ownerPhone) {}

    private Offer publishedOffer(String admin) throws Exception {
        long categoryId = dataOf(json(post("/api/admin/categories"), admin, """
                {"name":"Categoría moderación %d"}""".formatted(System.nanoTime() % 1_000_000))).get("id").asLong();
        categoryIds.add(categoryId);
        String phone = employerAccount();
        String owner = tokenOf(phone);
        long offerId = dataOf(json(post("/api/offers"), owner, """
                {"type":"JOB","categoryId":%d,"title":"Oferta moderada","description":"Descripción",
                 "responsibilities":"Responsabilidades","municipality":"Puerto Asís","salaryMin":null,
                 "salaryMax":null,"address":null}""".formatted(categoryId))).get("id").asLong();
        return new Offer(offerId, owner, phone);
    }

    private long accountId(String token) throws Exception {
        return dataOf(send(get("/api/me"), token)).get("id").asLong();
    }

    private JsonNode report(String token, long offerId) throws Exception {
        return dataOf(json(post("/api/reports"), token, """
                {"targetType":"OFFER","targetId":%d,"category":"SPAM","explanation":"Parece spam"}"""
                .formatted(offerId)));
    }

    // ---- reportes -----------------------------------------------------------------------------------------

    @Test
    void reportingIs201WithTheReportAndDuplicatesAre409() throws Exception {
        Offer offer = publishedOffer(adminToken());
        String reporter = tokenOf(verifiedAccount());
        String body = """
                {"targetType":"OFFER","targetId":%d,"category":"SPAM","explanation":"Parece spam"}"""
                .formatted(offer.id());

        expectOk(json(post("/api/reports"), reporter, body), 201, "/api/reports")
                .andExpect(jsonPath("$.data.id").isNumber())
                .andExpect(jsonPath("$.data.targetType").value("OFFER"))
                .andExpect(jsonPath("$.data.targetId").value(offer.id()))
                .andExpect(jsonPath("$.data.status").value("OPEN"));
        expectError(json(post("/api/reports"), reporter, body), 409, "REPORT_ALREADY_OPEN", "/api/reports");
    }

    @Test
    void reportErrorsUseTheEnvelopeWithTheirCatalogCode() throws Exception {
        String reporter = tokenOf(verifiedAccount());

        expectError(json(post("/api/reports"), reporter, "{}"), 400, "VALIDATION_FAILED", "/api/reports");
        expectError(json(post("/api/reports"), reporter, """
                {"targetType":"OFFER","targetId":999999999,"category":"SPAM"}"""), 404,
                "REPORTED_OFFER_NOT_FOUND", "/api/reports");
        expectError(json(post("/api/reports"), reporter, """
                {"targetType":"USER","targetId":%d,"category":"SUSPICIOUS_BEHAVIOR"}""".formatted(accountId(reporter))), 400,
                "CANNOT_REPORT_OWN_ACCOUNT", "/api/reports");
    }

    @Test
    void reportCategoriesMustMatchTheTargetAndOtherNeedsAnExplanation() throws Exception {
        Offer offer = publishedOffer(adminToken());
        String reporter = tokenOf(verifiedAccount());

        expectError(json(post("/api/reports"), reporter, """
                {"targetType":"OFFER","targetId":%d,"category":"IMPERSONATION"}""".formatted(offer.id())),
                400, "REPORT_CATEGORY_NOT_ALLOWED", "/api/reports")
                .andExpect(jsonPath("$.details[0].field").value("category"))
                .andExpect(jsonPath("$.details[0].code").value("REPORT_CATEGORY_NOT_ALLOWED"));
        expectError(json(post("/api/reports"), reporter, """
                {"targetType":"USER","targetId":%d,"category":"ILLEGAL"}""".formatted(accountId(offer.owner()))),
                400, "REPORT_CATEGORY_NOT_ALLOWED", "/api/reports");
        expectError(json(post("/api/reports"), reporter, """
                {"targetType":"OFFER","targetId":%d,"category":"OTHER","explanation":"   "}""".formatted(offer.id())),
                400, "REPORT_EXPLANATION_REQUIRED", "/api/reports")
                .andExpect(jsonPath("$.details[0].field").value("explanation"));
        expectError(json(post("/api/reports"), reporter, """
                {"targetType":"OFFER","targetId":%d,"category":"FRAUD"}""".formatted(offer.id())),
                400, "MALFORMED_REQUEST", "/api/reports");
        expectError(json(post("/api/reports"), reporter, """
                {"targetType":"OFFER","targetId":999999999,"category":"IMPERSONATION"}"""),
                400, "REPORT_CATEGORY_NOT_ALLOWED", "/api/reports");
        expectOk(json(post("/api/reports"), reporter, """
                {"targetType":"OFFER","targetId":%d,"category":"OTHER","explanation":"  Pide dinero  "}"""
                .formatted(offer.id())), 201, "/api/reports")
                .andExpect(jsonPath("$.data.category").value("OTHER"));
    }

    @Test
    void reportsCarryTheTargetSummaryWithoutPhonesOrTheReporter() throws Exception {
        String admin = adminToken();
        Offer offer = publishedOffer(admin);
        String reporter = tokenOf(verifiedAccount());
        long offerReport = report(reporter, offer.id()).get("id").asLong();
        long ownerId = accountId(offer.owner());
        long userReport = dataOf(json(post("/api/reports"), reporter, """
                {"targetType":"USER","targetId":%d,"category":"HARASSMENT"}""".formatted(ownerId))).get("id").asLong();

        String body = expectOk(send(get("/api/admin/reports?size=100"), admin), 200, "/api/admin/reports")
                .andExpect(jsonPath("$.data.content[?(@.id==" + offerReport + ")].target.title").value("Oferta moderada"))
                .andExpect(jsonPath("$.data.content[?(@.id==" + offerReport + ")].target.offerStatus").value("PENDING_REVIEW"))
                .andExpect(jsonPath("$.data.content[?(@.id==" + offerReport + ")].target.accountId").value((int) ownerId))
                .andExpect(jsonPath("$.data.content[?(@.id==" + offerReport + ")].target.accountStatus").isNotEmpty())
                .andExpect(jsonPath("$.data.content[?(@.id==" + userReport + ")].target.accountId").value((int) ownerId))
                .andExpect(jsonPath("$.data.content[?(@.id==" + userReport + ")].target.title").value((Object) null))
                .andExpect(jsonPath("$.data.page.size").value(100))
                .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain(offer.ownerPhone()).doesNotContain("reporter");
    }

    @Test
    void openingTheContactOfAReportIs200AndEveryOpeningIsRecordedInTheHistory() throws Exception {
        String admin = adminToken();
        Offer offer = publishedOffer(admin);
        String reporter = tokenOf(verifiedAccount());
        long reportId = report(reporter, offer.id()).get("id").asLong();
        long ownerId = accountId(offer.owner());
        long userReportId = dataOf(json(post("/api/reports"), reporter, """
                {"targetType":"USER","targetId":%d,"category":"IMPERSONATION"}""".formatted(ownerId))).get("id").asLong();
        String path = "/api/admin/reports/" + reportId + "/contact";
        String userPath = "/api/admin/reports/" + userReportId + "/contact";

        for (int i = 0; i < 2; i++) {
            expectOk(send(get(path), admin), 200, path)
                    .andExpect(jsonPath("$.data.accountId").value((int) ownerId))
                    .andExpect(jsonPath("$.data.phone").value(offer.ownerPhone()))
                    .andExpect(jsonPath("$.data.whatsappUrl").value(org.hamcrest.Matchers.startsWith("https://wa.me/")));
        }
        expectOk(send(get(userPath), admin), 200, userPath)
                .andExpect(jsonPath("$.data.accountId").value((int) ownerId));

        expectOk(send(get("/api/admin/actions?size=100"), admin), 200, "/api/admin/actions")
                .andExpect(jsonPath("$.data.content[?(@.action=='CONTACT_OPENED' && @.targetId==" + ownerId + ")]",
                        org.hamcrest.Matchers.hasSize(3)))
                .andExpect(jsonPath("$.data.content[?(@.action=='CONTACT_OPENED' && @.targetId==" + ownerId
                        + " && @.targetType=='USER')].reason",
                        org.hamcrest.Matchers.hasItem("Reporte #" + reportId + " sobre la oferta #" + offer.id())));
        // La cuenta contactada no recibe ningún aviso por el contacto.
        expectOk(send(get("/api/notifications/mine?size=100"), offer.owner()), 200, "/api/notifications/mine")
                .andExpect(jsonPath("$.data.content[?(@.action=='CONTACT_OPENED')]", org.hamcrest.Matchers.hasSize(0)));
    }

    @Test
    void theContactOfAReportFailsWithTheCatalogCodeAndRecordsNothing() throws Exception {
        String admin = adminToken();
        Offer offer = publishedOffer(admin);
        long reportId = report(tokenOf(verifiedAccount()), offer.id()).get("id").asLong();
        String path = "/api/admin/reports/" + reportId + "/contact";

        expectError(send(get("/api/admin/reports/999999999/contact"), admin), 404, "REPORT_NOT_FOUND",
                "/api/admin/reports/999999999/contact");
        expectError(send(get(path), null), 401, "UNAUTHENTICATED", path);
        expectError(send(get(path), offer.owner()), 403, "ACCESS_DENIED", path);
        expectOk(send(get("/api/admin/actions?size=100"), admin), 200, "/api/admin/actions")
                .andExpect(jsonPath("$.data.content[?(@.action=='CONTACT_OPENED' && @.targetId==" + accountId(offer.owner()) + ")]",
                        org.hamcrest.Matchers.hasSize(0)));
    }

    @Test
    void openReportsArePaginatedAndResolvingReturnsTheReport() throws Exception {
        String admin = adminToken();
        Offer offer = publishedOffer(admin);
        long reportId = report(tokenOf(verifiedAccount()), offer.id()).get("id").asLong();

        expectOk(send(get("/api/admin/reports?size=100"), admin), 200, "/api/admin/reports")
                .andExpect(jsonPath("$.data.content[?(@.id==" + reportId + ")].targetId").value((int) offer.id()))
                .andExpect(jsonPath("$.data.page.size").value(100))
                .andExpect(jsonPath("$.data.pageable").doesNotExist());

        String path = "/api/admin/reports/" + reportId + "/resolution";
        expectOk(json(patch(path), admin, """
                {"decision":"RESOLVE","reason":"Confirmado"}"""), 200, path)
                .andExpect(jsonPath("$.data.id").value(reportId))
                .andExpect(jsonPath("$.data.status").value("RESOLVED"));
        expectError(json(patch(path), admin, """
                {"decision":"RESOLVE","reason":"Otra vez"}"""), 409, "REPORT_NOT_OPEN", path);
        expectError(json(patch("/api/admin/reports/999999999/resolution"), admin, """
                {"decision":"RESOLVE","reason":"Motivo"}"""), 404, "REPORT_NOT_FOUND",
                "/api/admin/reports/999999999/resolution");
    }

    @Test
    void theReviewQueueGroupsOpenReportsByTargetAndIsPaginated() throws Exception {
        String admin = adminToken();
        Offer offer = publishedOffer(admin);
        report(tokenOf(verifiedAccount()), offer.id());
        report(tokenOf(verifiedAccount()), offer.id());

        expectOk(send(get("/api/admin/reports/queue?size=100"), admin), 200, "/api/admin/reports/queue")
                .andExpect(jsonPath("$.data.content[?(@.targetId==" + offer.id() + ")].reportCount").value(2))
                .andExpect(jsonPath("$.data.content[?(@.targetId==" + offer.id() + ")].targetType").value("OFFER"))
                .andExpect(jsonPath("$.data.content[?(@.targetId==" + offer.id() + ")].reviewRequired").value(false))
                .andExpect(jsonPath("$.data.page.size").value(100))
                .andExpect(jsonPath("$.data.page.totalElements").isNumber());
        JsonNode all = dataOf(send(get("/api/admin/reports/queue?size=100"), admin));
        assertThat(all.get("page").get("totalElements").asLong()).isEqualTo(all.get("content").size());
        expectOk(send(get("/api/admin/reports/queue?size=1&page=0"), admin), 200, "/api/admin/reports/queue")
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.page.totalElements").value(all.get("page").get("totalElements").asLong()));
        expectError(send(get("/api/admin/reports/queue?sort=reportCount"), admin), 400, "INVALID_PARAMETER",
                "/api/admin/reports/queue");
    }

    // ---- moderación de ofertas y cuentas ------------------------------------------------------------------

    @Test
    void moderatingAnOfferReturnsTheOfferAndAnUnknownActionIs400() throws Exception {
        String admin = adminToken();
        Offer offer = publishedOffer(admin);
        String path = "/api/admin/offers/" + offer.id() + "/moderation";

        expectOk(json(patch(path + "?action=reject"), admin, REASON), 200, path)
                .andExpect(jsonPath("$.data.id").value(offer.id()))
                .andExpect(jsonPath("$.data.status").value("REJECTED"));
        expectError(json(patch(path + "?action=zzz"), admin, REASON), 400, "INVALID_PARAMETER", path)
                .andExpect(jsonPath("$.details[0].field").value("action"));
        expectError(json(patch("/api/admin/offers/999999999/moderation?action=HIDE"), admin, REASON), 404,
                "OFFER_NOT_FOUND", "/api/admin/offers/999999999/moderation");
    }

    @Test
    void closingAnOfferByModerationClosesItsOpenApplicationsToo() throws Exception {
        String admin = adminToken();
        Offer offer = publishedOffer(admin);
        json(patch("/api/admin/offers/" + offer.id() + "/review"), admin, """
                {"approved":true,"reason":"Cumple las reglas"}""");
        String applicant = tokenOf(verifiedAccount());
        long applicationId = dataOf(json(post("/api/applications"), applicant, """
                {"offerId":%d}""".formatted(offer.id()))).get("id").asLong();
        String path = "/api/admin/offers/" + offer.id() + "/moderation";

        expectOk(json(patch(path + "?action=CLOSE"), admin, REASON), 200, path)
                .andExpect(jsonPath("$.data.status").value("CLOSED"));

        JsonNode mine = dataOf(send(get("/api/applications/mine?size=100"), applicant)).get("content");
        assertThat(mine).filteredOn(item -> item.get("id").asLong() == applicationId)
                .extracting(item -> item.get("status").asString()).containsExactly("CLOSED");
    }

    // ---- acciones de moderación sobre ofertas según su estado ----------------------------------------------

    private Offer activeOffer(String admin) throws Exception {
        Offer offer = publishedOffer(admin);
        json(patch("/api/admin/offers/" + offer.id() + "/review"), admin, """
                {"approved":true,"reason":"Cumple las reglas"}""");
        return offer;
    }

    private org.springframework.test.web.servlet.ResultActions moderate(String token, long offerId, String action)
            throws Exception {
        return json(patch("/api/admin/offers/" + offerId + "/moderation?action=" + action), token, REASON);
    }

    private String statusOf(long offerId) {
        return jdbc.queryForObject("select status from job_offers where id = ?", String.class, offerId);
    }

    @Test
    void hidingAnActiveOfferTakesItOffThePublicListingAndRecordsTheDecision() throws Exception {
        String admin = adminToken();
        Offer offer = activeOffer(admin);
        String path = "/api/admin/offers/" + offer.id() + "/moderation";

        expectOk(moderate(admin, offer.id(), "HIDE"), 200, path)
                .andExpect(jsonPath("$.data.status").value("HIDDEN"))
                .andExpect(jsonPath("$.data.reviewReason").value("Motivo de la decisión"));

        expectError(send(get("/api/offers/" + offer.id()), null), 404, "OFFER_NOT_FOUND", "/api/offers/" + offer.id());
        expectOk(send(get("/api/admin/actions?size=100"), admin), 200, "/api/admin/actions")
                .andExpect(jsonPath("$.data.content[?(@.targetId==" + offer.id() + ")].action")
                        .value(org.hamcrest.Matchers.hasItem("HIDE")))
                .andExpect(jsonPath("$.data.content[?(@.targetId==" + offer.id() + ")].reason")
                        .value(org.hamcrest.Matchers.hasItem("Motivo de la decisión")));
    }

    @Test
    void restoringAHiddenOrARejectedOfferMakesItActiveAndPublicAgain() throws Exception {
        String admin = adminToken();
        Offer hidden = activeOffer(admin);
        moderate(admin, hidden.id(), "HIDE");
        Offer rejected = publishedOffer(admin);
        moderate(admin, rejected.id(), "REJECT");

        for (Offer offer : new Offer[] {hidden, rejected}) {
            String path = "/api/admin/offers/" + offer.id() + "/moderation";
            expectOk(moderate(admin, offer.id(), "RESTORE"), 200, path)
                    .andExpect(jsonPath("$.data.status").value("ACTIVE"));
            expectOk(send(get("/api/offers/" + offer.id()), null), 200, "/api/offers/" + offer.id());
        }
    }

    @Test
    void closingAnActiveOrHiddenOfferClosesItsOpenApplications() throws Exception {
        String admin = adminToken();
        Offer active = activeOffer(admin);
        Offer hidden = activeOffer(admin);
        String applicant = tokenOf(verifiedAccount());
        long application = dataOf(json(post("/api/applications"), applicant, """
                {"offerId":%d}""".formatted(active.id()))).get("id").asLong();
        moderate(admin, hidden.id(), "HIDE");

        expectOk(moderate(admin, active.id(), "CLOSE"), 200, "/api/admin/offers/" + active.id() + "/moderation")
                .andExpect(jsonPath("$.data.status").value("CLOSED"));
        expectOk(moderate(admin, hidden.id(), "CLOSE"), 200, "/api/admin/offers/" + hidden.id() + "/moderation")
                .andExpect(jsonPath("$.data.status").value("CLOSED"));

        assertThat(jdbc.queryForObject("select status from job_applications where id = ?", String.class, application))
                .isEqualTo("CLOSED");
    }

    @Test
    void theAuthorGetsANoticeForEachHideRestoreAndClose() throws Exception {
        String admin = adminToken();
        Offer offer = activeOffer(admin);

        moderate(admin, offer.id(), "HIDE");
        moderate(admin, offer.id(), "RESTORE");
        moderate(admin, offer.id(), "CLOSE");

        JsonNode notices = dataOf(send(get("/api/notifications/mine?size=100"), offer.owner())).get("content");
        assertThat(notices).extracting(item -> item.get("action").asString())
                .contains("HIDE", "RESTORE", "CLOSE");
    }

    @Test
    void anActionTheStateDoesNotAdmitIs409AndChangesNothing() throws Exception {
        String admin = adminToken();
        Offer active = activeOffer(admin);
        Offer closed = activeOffer(admin);
        moderate(admin, closed.id(), "CLOSE");

        expectError(moderate(admin, closed.id(), "HIDE"), 409, "OFFER_STATE_INVALID",
                "/api/admin/offers/" + closed.id() + "/moderation");
        expectError(moderate(admin, closed.id(), "CLOSE"), 409, "OFFER_STATE_INVALID",
                "/api/admin/offers/" + closed.id() + "/moderation");
        for (String action : new String[] {"RESTORE", "APPROVE", "REJECT"}) {
            expectError(moderate(admin, active.id(), action), 409, "OFFER_STATE_INVALID",
                    "/api/admin/offers/" + active.id() + "/moderation");
        }

        assertThat(statusOf(active.id())).isEqualTo("ACTIVE");
        assertThat(statusOf(closed.id())).isEqualTo("CLOSED");
    }

    @Test
    void aMissingOrBlankReasonIs400WithTheFieldAndChangesNothing() throws Exception {
        String admin = adminToken();
        Offer offer = activeOffer(admin);
        String path = "/api/admin/offers/" + offer.id() + "/moderation";

        for (String body : new String[] {"{}", "{\"reason\":\"\"}", "{\"reason\":\"   \"}"}) {
            expectError(json(patch(path + "?action=HIDE"), admin, body), 400, "VALIDATION_FAILED", path)
                    .andExpect(jsonPath("$.details[?(@.field=='reason')]").isNotEmpty());
        }

        assertThat(statusOf(offer.id())).isEqualTo("ACTIVE");
    }

    @Test
    void aModeratorWithoutTheAdminRoleCanModerateAndOthersCannot() throws Exception {
        String admin = adminToken();
        Offer offer = activeOffer(admin);
        String path = "/api/admin/offers/" + offer.id() + "/moderation";

        expectError(moderate(null, offer.id(), "HIDE"), 401, "UNAUTHENTICATED", path);
        expectError(moderate(offer.owner(), offer.id(), "HIDE"), 403, "ACCESS_DENIED", path);
        assertThat(statusOf(offer.id())).isEqualTo("ACTIVE");

        expectOk(moderate(moderatorToken(), offer.id(), "HIDE"), 200, path)
                .andExpect(jsonPath("$.data.status").value("HIDDEN"));
    }

    @Test
    void suspendingAndRestoringAnAccountReturnTheAccountWithRolesAsText() throws Exception {
        String admin = adminToken();
        String targetToken = tokenOf(verifiedAccount());
        long targetId = accountId(targetToken);
        String suspension = "/api/admin/accounts/" + targetId + "/suspension";
        String restore = "/api/admin/accounts/" + targetId + "/restore";

        expectOk(json(patch(suspension), admin, """
                {"suspendedUntil":null,"reason":"Reportes acumulados"}"""), 200, suspension)
                .andExpect(jsonPath("$.data.id").value(targetId))
                .andExpect(jsonPath("$.data.status").value("SUSPENDED"))
                .andExpect(jsonPath("$.data.suspensionReason").value("Reportes acumulados"))
                .andExpect(jsonPath("$.data.roles[0]").value("USER"));
        expectOk(json(patch(restore), admin, REASON), 200, restore)
                .andExpect(jsonPath("$.data.id").value(targetId))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
        expectError(json(patch("/api/admin/accounts/999999999/restore"), admin, REASON), 404, "ACCOUNT_NOT_FOUND",
                "/api/admin/accounts/999999999/restore");
        expectError(json(patch(suspension), admin, """
                {"suspendedUntil":null}"""), 400, "VALIDATION_FAILED", suspension);
    }

    // ---- historial y avisos -------------------------------------------------------------------------------

    @Test
    void theActionHistoryIsPaginatedWithNumericTargetIdsAndTextActors() throws Exception {
        String admin = adminToken();
        Offer offer = publishedOffer(admin);
        json(patch("/api/admin/offers/" + offer.id() + "/moderation?action=HIDE"), admin, REASON);

        expectOk(send(get("/api/admin/actions?size=100"), admin), 200, "/api/admin/actions")
                .andExpect(jsonPath("$.data.content[?(@.targetId==" + offer.id() + ")].targetType").value("OFFER"))
                .andExpect(jsonPath("$.data.content[?(@.targetId==" + offer.id() + ")].action").value("HIDE"))
                .andExpect(jsonPath("$.data.content[0].targetId").isNumber())
                .andExpect(jsonPath("$.data.content[0].actorId").isString())
                .andExpect(jsonPath("$.data.page.size").value(100));
        expectOk(send(get("/api/admin/actions?size=1"), admin), 200, "/api/admin/actions")
                .andExpect(jsonPath("$.data.content.length()").value(1));
        expectError(send(get("/api/admin/actions?sort=zzz"), admin), 400, "INVALID_PARAMETER", "/api/admin/actions");
    }

    @Test
    void ownNoticesArePaginatedWithNumericTargetIds() throws Exception {
        String admin = adminToken();
        Offer offer = publishedOffer(admin);
        json(patch("/api/admin/offers/" + offer.id() + "/moderation?action=HIDE"), admin, REASON);

        expectOk(send(get("/api/notifications/mine"), offer.owner()), 200, "/api/notifications/mine")
                .andExpect(jsonPath("$.data.content[0].targetType").value("OFFER"))
                .andExpect(jsonPath("$.data.content[0].targetId").value(offer.id()))
                .andExpect(jsonPath("$.data.content[0].action").value("HIDE"))
                .andExpect(jsonPath("$.data.page.totalElements").value(1));
        expectOk(send(get("/api/notifications/mine"), tokenOf(verifiedAccount())), 200, "/api/notifications/mine")
                .andExpect(jsonPath("$.data.content").isEmpty());
    }

    // ---- apelaciones --------------------------------------------------------------------------------------

    @Test
    void appealingIs201ListedInTheQueueAndResolvingReturnsTheAppealWithAnEnumStatus() throws Exception {
        String admin = adminToken();
        Offer offer = publishedOffer(admin);
        json(patch("/api/admin/offers/" + offer.id() + "/moderation?action=REJECT"), admin, REASON);
        String body = """
                {"targetType":"OFFER","targetId":%d,"explanation":"La oferta cumple las reglas"}"""
                .formatted(offer.id());

        var created = json(post("/api/appeals"), offer.owner(), body);
        expectOk(created, 201, "/api/appeals")
                .andExpect(jsonPath("$.data.targetType").value("OFFER"))
                .andExpect(jsonPath("$.data.targetId").value(offer.id()))
                .andExpect(jsonPath("$.data.appellantId").isNumber())
                .andExpect(jsonPath("$.data.status").value("OPEN"));
        long appealId = dataOf(created).get("id").asLong();
        expectError(json(post("/api/appeals"), offer.owner(), body), 409, "APPEAL_ALREADY_OPEN", "/api/appeals");

        expectOk(send(get("/api/admin/appeals/queue?size=100"), admin), 200, "/api/admin/appeals/queue")
                .andExpect(jsonPath("$.data.content[?(@.id==" + appealId + ")].status").value("OPEN"))
                .andExpect(jsonPath("$.data.page.size").value(100));

        String path = "/api/admin/appeals/" + appealId + "/resolution";
        expectOk(json(patch(path), admin, """
                {"decision":"REJECT","reason":"Se mantiene la decisión"}"""), 200, path)
                .andExpect(jsonPath("$.data.id").value(appealId))
                .andExpect(jsonPath("$.data.status").value("REJECTED"))
                .andExpect(jsonPath("$.data.resolutionReason").value("Se mantiene la decisión"));
        expectError(json(patch(path), admin, """
                {"decision":"REJECT","reason":"Otra vez"}"""), 409, "APPEAL_NOT_OPEN", path);
    }

    @Test
    void appealErrorsUseTheEnvelopeWithTheirCatalogCode() throws Exception {
        String token = tokenOf(verifiedAccount());

        expectError(json(post("/api/appeals"), token, "{}"), 400, "VALIDATION_FAILED", "/api/appeals");
        expectError(json(post("/api/appeals"), token, """
                {"targetType":"REPORT","targetId":1,"explanation":"x"}"""), 400, "APPEAL_TARGET_INVALID",
                "/api/appeals");
        expectError(json(post("/api/appeals"), token, """
                {"targetType":"USER","targetId":%d,"explanation":"x"}""".formatted(accountId(token))), 403,
                "APPEAL_NOT_ALLOWED", "/api/appeals");
    }

    @Test
    void moderationEndpointsRequireAnAdministrativeRole() throws Exception {
        String user = tokenOf(verifiedAccount());

        expectError(send(get("/api/admin/actions"), user), 403, "ACCESS_DENIED", "/api/admin/actions");
        expectError(send(get("/api/admin/reports/queue"), user), 403, "ACCESS_DENIED", "/api/admin/reports/queue");
    }
}
