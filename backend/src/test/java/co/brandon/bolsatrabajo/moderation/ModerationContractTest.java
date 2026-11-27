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

    private long reportOf(String reporter, String targetType, long targetId, String category) throws Exception {
        return dataOf(json(post("/api/reports"), reporter, """
                {"targetType":"%s","targetId":%d,"category":"%s"}""".formatted(targetType, targetId, category)))
                .get("id").asLong();
    }

    private String resolutionBody(String decision, String action) {
        return """
                {"decision":"%s","reason":"Verificado con el titular"%s}""".formatted(decision,
                action == null ? "" : ",\"action\":\"" + action + "\"");
    }

    private String reportStatus(long reportId) {
        return jdbc.queryForObject("select status from moderation_reports where id = ?", String.class, reportId);
    }

    @Test
    void resolvingWithHideHidesTheOfferAndResolvesTheOtherReportsOfItToo() throws Exception {
        String admin = adminToken();
        Offer offer = publishedOffer(admin);
        long first = reportOf(tokenOf(verifiedAccount()), "OFFER", offer.id(), "FALSE_INFORMATION");
        long second = reportOf(tokenOf(verifiedAccount()), "OFFER", offer.id(), "SCAM");
        String path = "/api/admin/reports/" + first + "/resolution";

        expectOk(json(patch(path), admin, resolutionBody("RESOLVE", "HIDE")), 200, path)
                .andExpect(jsonPath("$.data.id").value(first))
                .andExpect(jsonPath("$.data.status").value("RESOLVED"))
                .andExpect(jsonPath("$.data.target.offerStatus").value("HIDDEN"));

        assertThat(statusOf(offer.id())).isEqualTo("HIDDEN");
        assertThat(reportStatus(second)).isEqualTo("RESOLVED");
        expectOk(send(get("/api/admin/reports?size=100"), admin), 200, "/api/admin/reports")
                .andExpect(jsonPath("$.data.content[?(@.id==" + first + ")]", org.hamcrest.Matchers.hasSize(0)))
                .andExpect(jsonPath("$.data.content[?(@.id==" + second + ")]", org.hamcrest.Matchers.hasSize(0)));
        expectOk(send(get("/api/admin/actions?size=100"), admin), 200, "/api/admin/actions")
                .andExpect(jsonPath("$.data.content[?(@.action=='HIDE' && @.targetId==" + offer.id() + ")]",
                        org.hamcrest.Matchers.hasSize(1)))
                .andExpect(jsonPath("$.data.content[?(@.action=='RESOLVE' && @.targetType=='REPORT' && @.targetId=="
                        + first + ")]", org.hamcrest.Matchers.hasSize(1)));
    }

    @Test
    void resolvingWithCloseAndRejectChangesTheOfferState() throws Exception {
        String admin = adminToken();
        Offer toClose = publishedOffer(admin);
        Offer toReject = publishedOffer(admin);
        long closeReport = reportOf(tokenOf(verifiedAccount()), "OFFER", toClose.id(), "SPAM");
        long rejectReport = reportOf(tokenOf(verifiedAccount()), "OFFER", toReject.id(), "ILLEGAL");

        expectOk(json(patch("/api/admin/reports/" + closeReport + "/resolution"), admin,
                resolutionBody("RESOLVE", "CLOSE")), 200, "/api/admin/reports/" + closeReport + "/resolution");
        expectOk(json(patch("/api/admin/reports/" + rejectReport + "/resolution"), admin,
                resolutionBody("RESOLVE", "REJECT")), 200, "/api/admin/reports/" + rejectReport + "/resolution");

        assertThat(statusOf(toClose.id())).isEqualTo("CLOSED");
        assertThat(statusOf(toReject.id())).isEqualTo("REJECTED");
    }

    @Test
    void resolvingWithSuspendSuspendsTheAccountTemporarilyOrPermanentlyAndRevokesItsSession() throws Exception {
        String admin = adminToken();
        String reporter = tokenOf(verifiedAccount());
        String temporary = tokenOf(verifiedAccount());
        String permanent = tokenOf(verifiedAccount());
        long temporaryId = accountId(temporary);
        long permanentId = accountId(permanent);
        long temporaryReport = reportOf(reporter, "USER", temporaryId, "HARASSMENT");
        long permanentReport = reportOf(reporter, "USER", permanentId, "SCAM_ATTEMPT");
        String until = java.time.Instant.now().plus(java.time.Duration.ofDays(7)).toString();

        expectOk(json(patch("/api/admin/reports/" + temporaryReport + "/resolution"), admin, """
                {"decision":"RESOLVE","reason":"Acoso confirmado","action":"SUSPEND","suspendedUntil":"%s"}"""
                .formatted(until)), 200, "/api/admin/reports/" + temporaryReport + "/resolution")
                .andExpect(jsonPath("$.data.status").value("RESOLVED"))
                .andExpect(jsonPath("$.data.target.accountStatus").value("SUSPENDED"));
        expectOk(json(patch("/api/admin/reports/" + permanentReport + "/resolution"), admin,
                resolutionBody("RESOLVE", "SUSPEND")), 200, "/api/admin/reports/" + permanentReport + "/resolution");

        assertThat(jdbc.queryForObject("select status from user_accounts where id = ?", String.class, temporaryId))
                .isEqualTo("SUSPENDED");
        assertThat(jdbc.queryForObject("select suspended_until is not null from user_accounts where id = ?",
                Boolean.class, temporaryId)).isTrue();
        assertThat(jdbc.queryForObject("select suspended_until is null from user_accounts where id = ?",
                Boolean.class, permanentId)).isTrue();
        expectError(send(get("/api/me"), permanent), 401, "UNAUTHENTICATED", "/api/me");
    }

    @Test
    void anActionThatDoesNotMatchIsRejectedAndAnUnknownOneIsMalformed() throws Exception {
        String admin = adminToken();
        Offer offer = publishedOffer(admin);
        long offerReport = reportOf(tokenOf(verifiedAccount()), "OFFER", offer.id(), "SPAM");
        String path = "/api/admin/reports/" + offerReport + "/resolution";

        expectError(json(patch(path), admin, resolutionBody("DISMISS", "HIDE")), 400, "REPORT_ACTION_NOT_ALLOWED", path);
        expectError(json(patch(path), admin, resolutionBody("RESOLVE", "SUSPEND")), 400, "REPORT_ACTION_NOT_ALLOWED",
                path);
        expectError(json(patch(path), admin, """
                {"decision":"RESOLVE","reason":"Motivo","suspendedUntil":"2099-01-01T00:00:00Z"}"""), 400,
                "REPORT_ACTION_NOT_ALLOWED", path);
        expectError(json(patch(path), admin, resolutionBody("RESOLVE", "ZZZ")), 400, "MALFORMED_REQUEST", path);
        expectError(json(patch(path), admin, """
                {"decision":"RESOLVE","action":"HIDE"}"""), 400, "VALIDATION_FAILED", path);

        assertThat(reportStatus(offerReport)).isEqualTo("OPEN");
        assertThat(statusOf(offer.id())).isEqualTo("PENDING_REVIEW");
    }

    @Test
    void anActionThatFailsLeavesTheReportOpenWithNothingRecorded() throws Exception {
        String admin = adminToken();
        Offer offer = publishedOffer(admin);
        moderate(admin, offer.id(), "CLOSE");
        long closedOfferReport = reportOf(tokenOf(verifiedAccount()), "OFFER", offer.id(), "SPAM");
        String path = "/api/admin/reports/" + closedOfferReport + "/resolution";

        expectError(json(patch(path), admin, resolutionBody("RESOLVE", "HIDE")), 409, "OFFER_STATE_INVALID", path);
        assertThat(reportStatus(closedOfferReport)).isEqualTo("OPEN");
        assertThat(jdbc.queryForObject("select count(*) from moderation_actions where target_type = 'REPORT' "
                + "and target_id = ?", Long.class, String.valueOf(closedOfferReport))).isZero();

        long adminId = accountId(admin);
        long adminReport = reportOf(tokenOf(verifiedAccount()), "USER", adminId, "IMPERSONATION");
        String adminPath = "/api/admin/reports/" + adminReport + "/resolution";
        expectError(json(patch(adminPath), moderatorToken(), resolutionBody("RESOLVE", "SUSPEND")), 403,
                "ADMIN_SUSPENSION_FORBIDDEN", adminPath);
        expectError(json(patch(adminPath), admin, """
                {"decision":"RESOLVE","reason":"Motivo","action":"SUSPEND","suspendedUntil":"2020-01-01T00:00:00Z"}"""),
                400, "SUSPENSION_END_INVALID", adminPath);
        assertThat(reportStatus(adminReport)).isEqualTo("OPEN");
        assertThat(jdbc.queryForObject("select status from user_accounts where id = ?", String.class, adminId))
                .isEqualTo("ACTIVE");
    }

    // ---- cascada de los reportes al decidir sobre una oferta ---------------------------------------------

    private String reportReason(long reportId) {
        return jdbc.queryForObject("select resolution_reason from moderation_reports where id = ?", String.class,
                reportId);
    }

    private org.springframework.test.web.servlet.ResultActions notices(String token) throws Exception {
        return expectOk(send(get("/api/notifications/mine?size=100"), token), 200, "/api/notifications/mine");
    }

    @Test
    void hidingAnOfferResolvesAllItsOpenReportsAsValidAndEachReporterIsTold() throws Exception {
        String admin = adminToken();
        Offer offer = publishedOffer(admin);
        String first = tokenOf(verifiedAccount());
        String second = tokenOf(verifiedAccount());
        String third = tokenOf(verifiedAccount());
        long a = reportOf(first, "OFFER", offer.id(), "SCAM");
        long b = reportOf(second, "OFFER", offer.id(), "SPAM");
        long c = reportOf(third, "OFFER", offer.id(), "FALSE_INFORMATION");

        expectOk(moderate(admin, offer.id(), "HIDE"), 200, "/api/admin/offers/" + offer.id() + "/moderation");

        for (long report : new long[] {a, b, c}) {
            assertThat(reportStatus(report)).isEqualTo("RESOLVED");
            assertThat(reportReason(report)).isEqualTo("Motivo de la decisión");
        }
        notices(first).andExpect(jsonPath("$.data.content[?(@.targetType=='REPORT' && @.targetId==" + a
                + " && @.action=='RESOLVE')].reason").value(org.hamcrest.Matchers.hasItem("Motivo de la decisión")));
        notices(third).andExpect(jsonPath("$.data.content[?(@.targetType=='REPORT' && @.targetId==" + c
                + " && @.action=='RESOLVE')]", org.hamcrest.Matchers.hasSize(1)));
        expectOk(send(get("/api/admin/actions?size=100"), admin), 200, "/api/admin/actions")
                .andExpect(jsonPath("$.data.content[?(@.targetType=='REPORT' && @.action=='RESOLVE' && (@.targetId=="
                        + a + " || @.targetId==" + b + " || @.targetId==" + c + "))]", org.hamcrest.Matchers.hasSize(3)));
    }

    @Test
    void rejectingAnOfferResolvesItsReportsAsValid() throws Exception {
        String admin = adminToken();
        Offer offer = publishedOffer(admin);
        long a = reportOf(tokenOf(verifiedAccount()), "OFFER", offer.id(), "ILLEGAL");
        long b = reportOf(tokenOf(verifiedAccount()), "OFFER", offer.id(), "SPAM");

        expectOk(moderate(admin, offer.id(), "REJECT"), 200, "/api/admin/offers/" + offer.id() + "/moderation");

        assertThat(reportStatus(a)).isEqualTo("RESOLVED");
        assertThat(reportStatus(b)).isEqualTo("RESOLVED");
    }

    @Test
    void approvingAnOfferSentToReviewByReportsDismissesThemAndMakesItPublicAgain() throws Exception {
        String admin = adminToken();
        Offer offer = publishedOffer(admin);
        expectOk(moderate(admin, offer.id(), "APPROVE"), 200, "/api/admin/offers/" + offer.id() + "/moderation");
        String reporter = tokenOf(verifiedAccount());
        long a = reportOf(reporter, "OFFER", offer.id(), "SPAM");
        long b = reportOf(tokenOf(verifiedAccount()), "OFFER", offer.id(), "SCAM");
        long c = reportOf(tokenOf(verifiedAccount()), "OFFER", offer.id(), "SPAM");
        assertThat(statusOf(offer.id())).isEqualTo("PENDING_REVIEW");
        expectError(send(get("/api/offers/" + offer.id()), null), 404, "OFFER_NOT_FOUND", "/api/offers/" + offer.id());

        expectOk(json(patch("/api/admin/offers/" + offer.id() + "/review"), admin, """
                {"approved":true,"reason":"Revisada, cumple las reglas"}"""), 200,
                "/api/admin/offers/" + offer.id() + "/review")
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.reportedForReview").value(false));

        for (long report : new long[] {a, b, c}) {
            assertThat(reportStatus(report)).isEqualTo("DISMISSED");
            assertThat(reportReason(report)).isEqualTo("Revisada, cumple las reglas");
        }
        expectOk(send(get("/api/offers/" + offer.id()), null), 200, "/api/offers/" + offer.id());
        notices(reporter).andExpect(jsonPath("$.data.content[?(@.targetType=='REPORT' && @.targetId==" + a
                + " && @.action=='DISMISS')]", org.hamcrest.Matchers.hasSize(1)));
    }

    @Test
    void closingAnOfferDismissesItsReportsWithAReasonThatSaysItWasClosed() throws Exception {
        String admin = adminToken();
        Offer offer = publishedOffer(admin);
        long a = reportOf(tokenOf(verifiedAccount()), "OFFER", offer.id(), "SPAM");
        long b = reportOf(tokenOf(verifiedAccount()), "OFFER", offer.id(), "SCAM");

        expectOk(moderate(admin, offer.id(), "CLOSE"), 200, "/api/admin/offers/" + offer.id() + "/moderation");

        for (long report : new long[] {a, b}) {
            assertThat(reportStatus(report)).isEqualTo("DISMISSED");
            assertThat(reportReason(report)).isEqualTo("La oferta se cerró. Motivo de la decisión");
        }
    }

    @Test
    void aDecisionTheOfferCannotTakeLeavesItsReportsOpen() throws Exception {
        String admin = adminToken();
        Offer offer = publishedOffer(admin);
        long report = reportOf(tokenOf(verifiedAccount()), "OFFER", offer.id(), "SPAM");
        expectOk(moderate(admin, offer.id(), "CLOSE"), 200, "/api/admin/offers/" + offer.id() + "/moderation");
        long later = reportOf(tokenOf(verifiedAccount()), "OFFER", offer.id(), "SCAM");

        expectError(moderate(admin, offer.id(), "HIDE"), 409, "OFFER_STATE_INVALID",
                "/api/admin/offers/" + offer.id() + "/moderation");

        assertThat(reportStatus(report)).isEqualTo("DISMISSED");
        assertThat(reportStatus(later)).isEqualTo("OPEN");
    }

    @Test
    void dismissingOneReportDoesNotDecideOnTheOfferNorOnTheOtherReports() throws Exception {
        String admin = adminToken();
        Offer offer = publishedOffer(admin);
        long first = reportOf(tokenOf(verifiedAccount()), "OFFER", offer.id(), "SPAM");
        long second = reportOf(tokenOf(verifiedAccount()), "OFFER", offer.id(), "SCAM");
        String path = "/api/admin/reports/" + first + "/resolution";

        expectOk(json(patch(path), admin, resolutionBody("DISMISS", null)), 200, path);

        assertThat(reportStatus(first)).isEqualTo("DISMISSED");
        assertThat(reportStatus(second)).isEqualTo("OPEN");
        assertThat(statusOf(offer.id())).isEqualTo("PENDING_REVIEW");
    }

    @Test
    void anOfferWithoutReportsIsDecidedAsBefore() throws Exception {
        String admin = adminToken();
        Offer offer = publishedOffer(admin);

        expectOk(moderate(admin, offer.id(), "HIDE"), 200, "/api/admin/offers/" + offer.id() + "/moderation")
                .andExpect(jsonPath("$.data.status").value("HIDDEN"))
                .andExpect(jsonPath("$.data.reportedForReview").value(false));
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

    // ---- avisos: marcar como leídos y contar --------------------------------------------------------------

    private long insertNotice(long recipientId, boolean read) {
        return jdbc.queryForObject("""
                insert into moderation_notices (recipient_id, target_type, target_id, action, reason, created_at, read_at)
                values (?, 'OFFER', '1', 'HIDE', 'Motivo', now(), ?) returning id""", Long.class, recipientId,
                read ? java.sql.Timestamp.from(java.time.Instant.parse("2026-11-20T11:00:00Z")) : null);
    }

    private String readAtOf(long noticeId) {
        return jdbc.queryForObject("select cast(read_at as varchar) from moderation_notices where id = ?",
                String.class, noticeId);
    }

    @Test
    void markingAnOwnNoticeReadIs200WithTheNoticeAndIsIdempotent() throws Exception {
        String token = tokenOf(verifiedAccount());
        long notice = insertNotice(accountId(token), false);
        String path = "/api/notifications/" + notice + "/read";

        expectOk(send(patch(path), token), 200, path)
                .andExpect(jsonPath("$.data.id").value(notice))
                .andExpect(jsonPath("$.data.readAt").isNotEmpty())
                .andExpect(jsonPath("$.details").isEmpty());
        String firstRead = readAtOf(notice);
        assertThat(firstRead).isNotNull();

        expectOk(send(patch(path), token), 200, path).andExpect(jsonPath("$.data.id").value(notice));
        assertThat(readAtOf(notice)).isEqualTo(firstRead);
    }

    @Test
    void markingAnAlreadyReadNoticeKeepsItsDate() throws Exception {
        String token = tokenOf(verifiedAccount());
        long notice = insertNotice(accountId(token), true);
        String before = readAtOf(notice);
        String path = "/api/notifications/" + notice + "/read";

        expectOk(send(patch(path), token), 200, path).andExpect(jsonPath("$.data.readAt").isNotEmpty());

        assertThat(readAtOf(notice)).isEqualTo(before);
    }

    @Test
    void aNoticeOfAnotherPersonOrOneThatDoesNotExistIs404NoticeNotFound() throws Exception {
        String owner = tokenOf(verifiedAccount());
        String other = tokenOf(verifiedAccount());
        long notice = insertNotice(accountId(owner), false);
        String ownPath = "/api/notifications/" + notice + "/read";
        String missingPath = "/api/notifications/999999999/read";

        expectError(send(patch(ownPath), other), 404, "NOTICE_NOT_FOUND", ownPath);
        expectError(send(patch(missingPath), other), 404, "NOTICE_NOT_FOUND", missingPath);

        assertThat(readAtOf(notice)).isNull();
    }

    @Test
    void aNonNumericNoticeIdIs400InvalidParameter() throws Exception {
        String token = tokenOf(verifiedAccount());

        expectError(send(patch("/api/notifications/abc/read"), token), 400, "INVALID_PARAMETER",
                "/api/notifications/abc/read");
    }

    @Test
    void markingAllReadIs200WithNullDataAndLeavesOtherPeopleAlone() throws Exception {
        String token = tokenOf(verifiedAccount());
        String other = tokenOf(verifiedAccount());
        long first = insertNotice(accountId(token), false);
        long second = insertNotice(accountId(token), false);
        long alreadyRead = insertNotice(accountId(token), true);
        String readBefore = readAtOf(alreadyRead);
        long foreign = insertNotice(accountId(other), false);

        expectOk(send(patch("/api/notifications/mine/read"), token), 200, "/api/notifications/mine/read")
                .andExpect(jsonPath("$.data").isEmpty());

        assertThat(readAtOf(first)).isNotNull();
        assertThat(readAtOf(second)).isNotNull();
        assertThat(readAtOf(alreadyRead)).isEqualTo(readBefore);
        assertThat(readAtOf(foreign)).isNull();
        expectOk(send(get("/api/notifications/mine/unread-count"), token), 200, "/api/notifications/mine/unread-count")
                .andExpect(jsonPath("$.data.count").value(0));
    }

    @Test
    void markingAllReadWithoutUnreadNoticesIsStill200() throws Exception {
        String token = tokenOf(verifiedAccount());

        expectOk(send(patch("/api/notifications/mine/read"), token), 200, "/api/notifications/mine/read")
                .andExpect(jsonPath("$.data").isEmpty());
    }

    @Test
    void theUnreadCountIsTheOwnUnreadNoticesOnly() throws Exception {
        String token = tokenOf(verifiedAccount());
        String other = tokenOf(verifiedAccount());
        insertNotice(accountId(token), false);
        insertNotice(accountId(token), false);
        insertNotice(accountId(token), true);
        insertNotice(accountId(other), false);

        expectOk(send(get("/api/notifications/mine/unread-count"), token), 200, "/api/notifications/mine/unread-count")
                .andExpect(jsonPath("$.data.count").value(2));
    }

    @Test
    void theUnreadCountWithoutNoticesIsZero() throws Exception {
        String token = tokenOf(verifiedAccount());

        expectOk(send(get("/api/notifications/mine/unread-count"), token), 200, "/api/notifications/mine/unread-count")
                .andExpect(jsonPath("$.data.count").value(0));
    }

    @Test
    void mineIsNeverReadAsANoticeId() throws Exception {
        String token = tokenOf(verifiedAccount());

        // Si «mine» se interpretara como id, esto sería un 400 por tipo; es el marcado de todos, un 200 con data nulo.
        expectOk(send(patch("/api/notifications/mine/read"), token), 200, "/api/notifications/mine/read");
    }

    @Test
    void theNoticeEndpointsRequireASession() throws Exception {
        expectError(send(get("/api/notifications/mine/unread-count"), null), 401, "UNAUTHENTICATED",
                "/api/notifications/mine/unread-count");
        expectError(send(patch("/api/notifications/1/read"), null), 401, "UNAUTHENTICATED",
                "/api/notifications/1/read");
        expectError(send(patch("/api/notifications/mine/read"), null), 401, "UNAUTHENTICATED",
                "/api/notifications/mine/read");
    }

    // ---- advertencias a cuentas ---------------------------------------------------------------------------

    private static String warnPath(long accountId) {
        return "/api/admin/accounts/" + accountId + "/warnings";
    }

    private static String warnBody(String reason) {
        return """
                {"reason":"%s"}""".formatted(reason);
    }

    @Test
    void warningAnAccountIs201WithTheRegisteredActionAndTheAccountStaysAsItWas() throws Exception {
        String moderator = moderatorToken();
        String target = tokenOf(verifiedAccount());
        long targetId = accountId(target);
        long moderatorId = accountId(moderator);

        expectOk(json(post(warnPath(targetId)), moderator, warnBody("Lenguaje ofensivo")), 201, warnPath(targetId))
                .andExpect(jsonPath("$.data.id").isNumber())
                .andExpect(jsonPath("$.data.actorId").value(String.valueOf(moderatorId)))
                .andExpect(jsonPath("$.data.targetType").value("USER"))
                .andExpect(jsonPath("$.data.targetId").value(targetId))
                .andExpect(jsonPath("$.data.action").value("WARN"))
                .andExpect(jsonPath("$.data.reason").value("Lenguaje ofensivo"))
                .andExpect(jsonPath("$.data.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.status").doesNotExist())
                .andExpect(jsonPath("$.statusCode").doesNotExist())
                .andExpect(jsonPath("$.error").doesNotExist());

        assertThat(jdbc.queryForObject("select status from user_accounts where id = ?", String.class, targetId))
                .isEqualTo("ACTIVE");
        expectOk(send(get("/api/me"), target), 200, "/api/me");
    }

    @Test
    void eachWarningIsItsOwnAction() throws Exception {
        String moderator = moderatorToken();
        long targetId = accountId(tokenOf(verifiedAccount()));

        long first = dataOf(json(post(warnPath(targetId)), moderator, warnBody("Primera"))).get("id").asLong();
        long second = dataOf(json(post(warnPath(targetId)), moderator, warnBody("Segunda"))).get("id").asLong();

        assertThat(second).isNotEqualTo(first);
        assertThat(jdbc.queryForObject("""
                select count(*) from moderation_actions where target_type = 'USER' and target_id = ? and action = 'WARN'""",
                Long.class, String.valueOf(targetId))).isEqualTo(2L);
    }

    @Test
    void aSuspendedAccountCanBeWarnedAndStaysSuspended() throws Exception {
        String admin = adminToken();
        long targetId = accountId(tokenOf(verifiedAccount()));
        json(patch("/api/admin/accounts/" + targetId + "/suspension"), admin, """
                {"suspendedUntil":null,"reason":"Reportes acumulados"}""");

        expectOk(json(post(warnPath(targetId)), admin, warnBody("Antes de restaurar")), 201, warnPath(targetId))
                .andExpect(jsonPath("$.data.action").value("WARN"));

        assertThat(jdbc.queryForObject("select status from user_accounts where id = ?", String.class, targetId))
                .isEqualTo("SUSPENDED");
    }

    @Test
    void theHistoryRecordsTheWarningWithTheModeratorAsActor() throws Exception {
        String moderator = moderatorToken();
        long moderatorId = accountId(moderator);
        long targetId = accountId(tokenOf(verifiedAccount()));
        json(post(warnPath(targetId)), moderator, warnBody("Aviso por spam"));

        expectOk(send(get("/api/admin/actions?size=100"), moderator), 200, "/api/admin/actions")
                .andExpect(jsonPath("$.data.content[?(@.action=='WARN' && @.targetId==" + targetId + ")]",
                        org.hamcrest.Matchers.hasSize(1)))
                .andExpect(jsonPath("$.data.content[?(@.action=='WARN' && @.targetId==" + targetId + ")].actorId")
                        .value(String.valueOf(moderatorId)))
                .andExpect(jsonPath("$.data.content[?(@.action=='WARN' && @.targetId==" + targetId + ")].reason")
                        .value("Aviso por spam"));
    }

    @Test
    void theWarnedAccountReceivesAnUnreadNoticeWithTheReason() throws Exception {
        String target = tokenOf(verifiedAccount());
        json(post(warnPath(accountId(target))), moderatorToken(), warnBody("Contenido inapropiado"));

        expectOk(send(get("/api/notifications/mine?size=100"), target), 200, "/api/notifications/mine")
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].targetType").value("USER"))
                .andExpect(jsonPath("$.data.content[0].action").value("WARN"))
                .andExpect(jsonPath("$.data.content[0].reason").value("Contenido inapropiado"))
                .andExpect(jsonPath("$.data.content[0].readAt").isEmpty());
        expectOk(send(get("/api/notifications/mine/unread-count"), target), 200, "/api/notifications/mine/unread-count")
                .andExpect(jsonPath("$.data.count").value(1));
    }

    @Test
    void anInvalidReasonIs400WithTheFieldAndNothingIsRegistered() throws Exception {
        String moderator = moderatorToken();
        long targetId = accountId(tokenOf(verifiedAccount()));

        for (String body : new String[] { "{}", warnBody("   "), warnBody("x".repeat(1001)) }) {
            expectError(json(post(warnPath(targetId)), moderator, body), 400, "VALIDATION_FAILED", warnPath(targetId))
                    .andExpect(jsonPath("$.details[?(@.field=='reason')]").isNotEmpty());
        }
        assertThat(jdbc.queryForObject("""
                select count(*) from moderation_actions where target_type = 'USER' and target_id = ? and action = 'WARN'""",
                Long.class, String.valueOf(targetId))).isZero();
    }

    @Test
    void warningAnUnknownAccountIs404AndABadIdentifierIs400() throws Exception {
        String moderator = moderatorToken();

        expectError(json(post(warnPath(999999999L)), moderator, warnBody("Motivo")), 404, "ACCOUNT_NOT_FOUND",
                warnPath(999999999L));
        expectError(json(post("/api/admin/accounts/abc/warnings"), moderator, warnBody("Motivo")), 400,
                "INVALID_PARAMETER", "/api/admin/accounts/abc/warnings");
    }

    @Test
    void warningNeedsAnAdministrativeRoleAndASession() throws Exception {
        long targetId = accountId(tokenOf(verifiedAccount()));

        expectError(json(post(warnPath(targetId)), tokenOf(verifiedAccount()), warnBody("Motivo")), 403,
                "ACCESS_DENIED", warnPath(targetId));
        expectError(json(post(warnPath(targetId)), null, warnBody("Motivo")), 401, "UNAUTHENTICATED", warnPath(targetId));
    }

    @Test
    void onlyAnAdministratorWarnsAnotherAdministrator() throws Exception {
        String administrator = adminToken();
        long administratorId = accountId(administrator);

        expectError(json(post(warnPath(administratorId)), moderatorToken(), warnBody("Motivo")), 403,
                "ADMIN_WARNING_FORBIDDEN", warnPath(administratorId));
        assertThat(jdbc.queryForObject("""
                select count(*) from moderation_actions where target_type = 'USER' and target_id = ? and action = 'WARN'""",
                Long.class, String.valueOf(administratorId))).isZero();

        expectOk(json(post(warnPath(administratorId)), adminToken(), warnBody("Uso indebido")), 201,
                warnPath(administratorId)).andExpect(jsonPath("$.data.action").value("WARN"));
    }

    @Test
    void anAdministratorCanWarnTheOnlyActiveAdministratorBecauseWarningDoesNotRemoveAccess() throws Exception {
        String administrator = adminToken();
        long administratorId = accountId(administrator);

        expectOk(json(post(warnPath(administratorId)), administrator, warnBody("Advertencia a mí mismo")), 201,
                warnPath(administratorId));
        expectOk(send(get("/api/me"), administrator), 200, "/api/me");
    }

    // ---- conteo de advertencias en las cuentas ------------------------------------------------------------

    private static final String ACCOUNTS = "/api/admin/accounts?sort=id,desc&size=100";

    private void warn(String actor, long accountId, String reason) throws Exception {
        expectOk(json(post(warnPath(accountId)), actor, warnBody(reason)), 201, warnPath(accountId));
    }

    @Test
    void theAccountListReportsTheWarningCountOfEachAccount() throws Exception {
        String moderator = moderatorToken();
        long clean = accountId(tokenOf(verifiedAccount()));
        long warned = accountId(tokenOf(verifiedAccount()));
        warn(moderator, warned, "Primera");
        warn(moderator, warned, "Segunda");
        warn(moderator, warned, "Tercera");

        expectOk(send(get(ACCOUNTS), moderator), 200, "/api/admin/accounts")
                .andExpect(jsonPath("$.data.content[?(@.id==" + clean + ")].warningCount").value(0))
                .andExpect(jsonPath("$.data.content[?(@.id==" + warned + ")].warningCount").value(3))
                .andExpect(jsonPath("$.data.page.size").value(100))
                .andExpect(jsonPath("$.data.pageable").doesNotExist());
    }

    @Test
    void theCountIgnoresOtherActionsAndTheWarningsOfOtherAccounts() throws Exception {
        String admin = adminToken();
        long target = accountId(tokenOf(verifiedAccount()));
        long other = accountId(tokenOf(verifiedAccount()));
        warn(admin, target, "Una sola");
        warn(admin, other, "Otra cuenta");
        warn(admin, other, "Otra cuenta, otra vez");
        json(patch("/api/admin/accounts/" + target + "/suspension"), admin, """
                {"suspendedUntil":null,"reason":"Suspensión"}""");
        json(patch("/api/admin/accounts/" + target + "/restore"), admin, REASON);

        expectOk(send(get(ACCOUNTS), admin), 200, "/api/admin/accounts")
                .andExpect(jsonPath("$.data.content[?(@.id==" + target + ")].warningCount").value(1))
                .andExpect(jsonPath("$.data.content[?(@.id==" + other + ")].warningCount").value(2));
    }

    @Test
    void suspendingAndRestoringAnAccountReturnItsWarningCount() throws Exception {
        String admin = adminToken();
        long target = accountId(tokenOf(verifiedAccount()));
        warn(admin, target, "Primera");
        warn(admin, target, "Segunda");
        String suspension = "/api/admin/accounts/" + target + "/suspension";
        String restore = "/api/admin/accounts/" + target + "/restore";

        expectOk(json(patch(suspension), admin, """
                {"suspendedUntil":null,"reason":"Reportes acumulados"}"""), 200, suspension)
                .andExpect(jsonPath("$.data.warningCount").value(2));
        expectOk(json(patch(restore), admin, REASON), 200, restore)
                .andExpect(jsonPath("$.data.warningCount").value(2));
    }

    @Test
    void anAccountListedAfterAWarningHasTheSameObjectAsTheOneSuspendReturns() throws Exception {
        String admin = adminToken();
        long target = accountId(tokenOf(verifiedAccount()));
        warn(admin, target, "Primera");
        JsonNode suspended = dataOf(json(patch("/api/admin/accounts/" + target + "/suspension"), admin, """
                {"suspendedUntil":null,"reason":"Reportes acumulados"}"""));
        JsonNode listed = null;
        for (JsonNode item : dataOf(send(get(ACCOUNTS), admin)).get("content")) {
            if (item.get("id").asLong() == target) {
                listed = item;
            }
        }

        assertThat(listed).isNotNull();
        assertThat(suspended.propertyNames()).containsExactlyElementsOf(listed.propertyNames());
        assertThat(listed.propertyNames()).contains("warningCount");
    }

    @Test
    void theAccountListRejectsAnInvalidSortAndNeedsAnAdministrativeRoleAndASession() throws Exception {
        expectError(send(get("/api/admin/accounts?sort=otro"), moderatorToken()), 400, "INVALID_PARAMETER",
                "/api/admin/accounts");
        expectError(send(get("/api/admin/accounts"), tokenOf(verifiedAccount())), 403, "ACCESS_DENIED",
                "/api/admin/accounts");
        expectError(send(get("/api/admin/accounts"), null), 401, "UNAUTHENTICATED", "/api/admin/accounts");
    }
}
