package co.brandon.bolsatrabajo.applications;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import org.junit.jupiter.api.Test;

import co.brandon.bolsatrabajo.ApiContractIntegrationTest;
import tools.jackson.databind.JsonNode;

/** Contrato de postulaciones y perfiles laborales: éxito, creación, paginación y errores. */
class ApplicationsContractTest extends ApiContractIntegrationTest {
    /** Una oferta activa de una empresa verificada, con su administrador para operar sobre ella. */
    private record Scenario(String admin, String employer, long offerId) {}

    private Scenario activeOffer() throws Exception {
        String admin = adminToken();
        long categoryId = dataOf(json(post("/api/admin/categories"), admin, """
                {"name":"Categoría postulación %d"}""".formatted(System.nanoTime() % 1_000_000))).get("id").asLong();
        categoryIds.add(categoryId);
        String employerPhone = employerAccount();
        String employer = tokenOf(employerPhone);
        long offerId = dataOf(json(post("/api/offers"), employer, """
                {"type":"JOB","categoryId":%d,"title":"Oferta de postulación","description":"Descripción",
                 "responsibilities":"Responsabilidades","municipality":"Puerto Asís","salaryMin":null,
                 "salaryMax":null,"address":null}""".formatted(categoryId))).get("id").asLong();
        json(patch("/api/admin/offers/" + offerId + "/review"), admin, """
                {"approved":true,"reason":"Cumple las reglas"}""");
        return new Scenario(admin, employer, offerId);
    }

    /** Verifica la empresa de {@code employer} para que pueda ver el contacto de los postulantes. */
    private String verifiedCompanyToken(Scenario scenario) throws Exception {
        long verificationId = dataOf(json(post("/api/me/company-verification"), scenario.employer(), """
                {"companyName":"Empresa contrato","taxId":"900123456","checkDigit":"7"}""")).get("id").asLong();
        json(patch("/api/admin/company-verifications/" + verificationId), scenario.admin(), """
                {"approved":true,"reason":"Documentos válidos"}""");
        return scenario.employer();
    }

    private JsonNode apply(String token, long offerId) throws Exception {
        return dataOf(json(post("/api/applications"), token, """
                {"offerId":%d}""".formatted(offerId)));
    }

    // ---- postulaciones ------------------------------------------------------------------------------------

    @Test
    void applyingIs201WithTheApplication() throws Exception {
        Scenario scenario = activeOffer();
        String applicant = tokenOf(verifiedAccount());

        expectOk(json(post("/api/applications"), applicant, """
                {"offerId":%d}""".formatted(scenario.offerId())), 201, "/api/applications")
                .andExpect(jsonPath("$.data.id").isNumber())
                .andExpect(jsonPath("$.data.offerId").value(scenario.offerId()))
                .andExpect(jsonPath("$.data.offerTitle").value("Oferta de postulación"))
                .andExpect(jsonPath("$.data.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.data.appliedAt").isNotEmpty());
    }

    @Test
    void creationAndOwnListingReturnTheSameFields() throws Exception {
        Scenario scenario = activeOffer();
        String applicant = tokenOf(verifiedAccount());
        JsonNode created = apply(applicant, scenario.offerId());

        JsonNode listed = dataOf(send(get("/api/applications/mine"), applicant)).get("content").get(0);

        assertThat(created.propertyNames()).containsExactlyElementsOf(listed.propertyNames());
        assertThat(created.get("id")).isEqualTo(listed.get("id"));
    }

    @Test
    void applicationErrorsUseTheEnvelopeWithTheirCatalogCode() throws Exception {
        Scenario scenario = activeOffer();
        String applicant = tokenOf(verifiedAccount());
        apply(applicant, scenario.offerId());

        expectError(json(post("/api/applications"), applicant, """
                {"offerId":%d}""".formatted(scenario.offerId())), 409, "ALREADY_APPLIED", "/api/applications");
        expectError(json(post("/api/applications"), scenario.employer(), """
                {"offerId":%d}""".formatted(scenario.offerId())), 409, "CANNOT_APPLY_TO_OWN_OFFER",
                "/api/applications");
        expectError(json(post("/api/applications"), applicant, """
                {"offerId":999999999}"""), 404, "OFFER_NOT_FOUND", "/api/applications");
        expectError(json(post("/api/applications"), applicant, "{}"), 400, "VALIDATION_FAILED",
                "/api/applications");
    }

    @Test
    void ownApplicationsArePaginatedAndRejectInvalidSort() throws Exception {
        Scenario first = activeOffer();
        Scenario second = activeOffer();
        String applicant = tokenOf(verifiedAccount());
        long firstApplication = apply(applicant, first.offerId()).get("id").asLong();
        long secondApplication = apply(applicant, second.offerId()).get("id").asLong();

        expectOk(send(get("/api/applications/mine?size=1"), applicant), 200, "/api/applications/mine")
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(secondApplication))
                .andExpect(jsonPath("$.data.page.totalElements").value(2))
                .andExpect(jsonPath("$.data.page.totalPages").value(2))
                .andExpect(jsonPath("$.data.pageable").doesNotExist());
        expectOk(send(get("/api/applications/mine?size=1&page=1"), applicant), 200, "/api/applications/mine")
                .andExpect(jsonPath("$.data.content[0].id").value(firstApplication));
        expectError(send(get("/api/applications/mine?sort=applicant"), applicant), 400, "INVALID_PARAMETER",
                "/api/applications/mine");
    }

    @Test
    void anEmptyOwnListIsAnEmptyPageWith200() throws Exception {
        expectOk(send(get("/api/applications/mine"), tokenOf(verifiedAccount())), 200, "/api/applications/mine")
                .andExpect(jsonPath("$.data.content").isEmpty())
                .andExpect(jsonPath("$.data.page.totalElements").value(0));
    }

    // ---- empresa titular ----------------------------------------------------------------------------------

    @Test
    void theOwnerSeesApplicantsPaginatedAndWithoutPhones() throws Exception {
        Scenario scenario = activeOffer();
        String firstApplicant = tokenOf(verifiedAccount());
        apply(firstApplicant, scenario.offerId());
        apply(tokenOf(verifiedAccount()), scenario.offerId());
        long firstApplicantId = dataOf(send(get("/api/me"), firstApplicant)).get("id").asLong();
        String path = "/api/offers/" + scenario.offerId() + "/applications";

        expectOk(send(get(path + "?size=100"), scenario.employer()), 200, path)
                .andExpect(jsonPath("$.data.content[?(@.applicantId==" + firstApplicantId + ")]",
                        org.hamcrest.Matchers.hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].applicantId").isNumber())
                .andExpect(jsonPath("$.data.content[1].applicantId").isNumber())
                .andExpect(jsonPath("$.data.content[0].phone").doesNotExist());
        expectError(send(get(path), null), 401, "UNAUTHENTICATED", path);
        expectOk(send(get(path + "?size=1"), scenario.employer()), 200, path)
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].applicantName").value("Ana Torres"))
                .andExpect(jsonPath("$.data.content[0].contactAvailable").value(false))
                .andExpect(jsonPath("$.data.content[0].phone").doesNotExist())
                .andExpect(jsonPath("$.data.page.totalElements").value(2));
    }

    @Test
    void anotherAccountCannotListApplicantsOfSomeoneElsesOffer() throws Exception {
        Scenario scenario = activeOffer();
        String path = "/api/offers/" + scenario.offerId() + "/applications";

        expectError(send(get(path), tokenOf(verifiedAccount())), 404, "OFFER_NOT_FOUND", path);
    }

    @Test
    void updatingTheStatusReturnsTheApplicationAndAnInvalidTransitionIs409() throws Exception {
        Scenario scenario = activeOffer();
        String applicant = tokenOf(verifiedAccount());
        long applicationId = apply(applicant, scenario.offerId()).get("id").asLong();
        long applicantId = dataOf(send(get("/api/me"), applicant)).get("id").asLong();
        String path = "/api/applications/" + applicationId + "/status";

        expectOk(json(patch(path), scenario.employer(), """
                {"status":"IN_REVIEW"}"""), 200, path)
                .andExpect(jsonPath("$.data.id").value(applicationId))
                .andExpect(jsonPath("$.data.applicantId").value(applicantId))
                .andExpect(jsonPath("$.data.status").value("IN_REVIEW"))
                .andExpect(jsonPath("$.data.applicantName").value("Ana Torres"));
        expectError(json(patch(path), scenario.employer(), """
                {"status":"SUBMITTED"}"""), 409, "APPLICATION_STATUS_INVALID", path);
        expectError(json(patch("/api/applications/999999999/status"), scenario.employer(), """
                {"status":"ACCEPTED"}"""), 404, "APPLICATION_NOT_FOUND", "/api/applications/999999999/status");
    }

    @Test
    void contactIsRevealedOnlyToAVerifiedCompany() throws Exception {
        Scenario scenario = activeOffer();
        String applicantPhone = verifiedAccount();
        long applicationId = apply(tokenOf(applicantPhone), scenario.offerId()).get("id").asLong();
        String path = "/api/applications/" + applicationId + "/contact";

        expectError(send(get(path), scenario.employer()), 403, "VERIFIED_COMPANY_REQUIRED", path);
        expectError(send(get(path), null), 401, "UNAUTHENTICATED", path);

        String verified = verifiedCompanyToken(scenario);
        expectOk(send(get(path), verified), 200, path)
                .andExpect(jsonPath("$.data.phone").value(applicantPhone))
                .andExpect(jsonPath("$.data.whatsappUrl").value(org.hamcrest.Matchers.startsWith(
                        "https://wa.me/" + applicantPhone.substring(1) + "?text=")));
        expectError(send(get("/api/applications/999999999/contact"), verified), 404, "APPLICATION_NOT_FOUND",
                "/api/applications/999999999/contact");
        expectError(send(get("/api/applications/abc/contact"), verified), 400, "INVALID_PARAMETER",
                "/api/applications/abc/contact");
    }

    @Test
    void anotherVerifiedCompanyCannotRevealTheContactOfSomeoneElsesApplicant() throws Exception {
        Scenario scenario = activeOffer();
        long applicationId = apply(tokenOf(verifiedAccount()), scenario.offerId()).get("id").asLong();
        String path = "/api/applications/" + applicationId + "/contact";
        Scenario other = activeOffer();

        expectError(send(get(path), verifiedCompanyToken(other)), 404, "APPLICATION_NOT_FOUND", path);
    }

    // ---- perfiles laborales -------------------------------------------------------------------------------

    private static final String PROFILE = """
            {"skills":"Soldadura y carpintería","experience":"Cinco años en obra civil",
             "bio":"Trabajador responsable","available":true,"publiclyVisible":true,
             "experienceRange":"OVER_FIVE","skillTypes":["CONSTRUCTION","TECHNICAL_TRADES"]}""";

    @Test
    void anAccountWithoutProfileGetsNullDataWith200() throws Exception {
        expectOk(send(get("/api/profiles/me"), tokenOf(verifiedAccount())), 200, "/api/profiles/me")
                .andExpect(jsonPath("$.data").value((Object) null));
    }

    @Test
    void savingAndReadingTheOwnProfileReturnTheSameObject() throws Exception {
        String token = tokenOf(verifiedAccount());

        expectOk(json(put("/api/profiles/me"), token, PROFILE), 200, "/api/profiles/me")
                .andExpect(jsonPath("$.data.skills").value("Soldadura y carpintería"))
                .andExpect(jsonPath("$.data.available").value(true))
                .andExpect(jsonPath("$.data.updatedAt").isNotEmpty());
        JsonNode saved = dataOf(json(put("/api/profiles/me"), token, PROFILE));
        JsonNode read = dataOf(send(get("/api/profiles/me"), token));

        assertThat(saved.propertyNames()).containsExactlyElementsOf(read.propertyNames());
        assertThat(saved.get("skills")).isEqualTo(read.get("skills"));
    }

    @Test
    void anInvalidProfileIs400WithFieldDetails() throws Exception {
        expectError(json(put("/api/profiles/me"), tokenOf(verifiedAccount()), """
                {"skills":"","experience":"","bio":"","available":true,"publiclyVisible":true,"skillTypes":["BEAUTY"]}"""), 400,
                "VALIDATION_FAILED", "/api/profiles/me").andExpect(jsonPath("$.details[?(@.field=='skills')].code").value("NOT_BLANK"));
    }

    @Test
    void profileSearchIsAPaginatedCollectionWithoutPhones() throws Exception {
        String token = tokenOf(verifiedAccount());
        json(put("/api/profiles/me"), token, PROFILE);

        expectOk(send(get("/api/profiles?q=Soldadura&size=5"), token), 200, "/api/profiles")
                .andExpect(jsonPath("$.data.content").isArray())
                .andExpect(jsonPath("$.data.content[0].skills").value("Soldadura y carpintería"))
                .andExpect(jsonPath("$.data.content[0].phone").doesNotExist())
                .andExpect(jsonPath("$.data.page.size").value(5))
                .andExpect(jsonPath("$.data.pageable").doesNotExist());
        expectOk(send(get("/api/profiles?q=" + System.nanoTime()), token), 200, "/api/profiles")
                .andExpect(jsonPath("$.data.content").isEmpty());
        expectError(send(get("/api/profiles?sort=zzz"), token), 400, "INVALID_PARAMETER", "/api/profiles");
    }

    // ---- cierre de la oferta y sus postulaciones ----------------------------------------------------------

    private void setStatus(String employer, long applicationId, String status) throws Exception {
        expectOk(json(patch("/api/applications/" + applicationId + "/status"), employer, """
                {"status":"%s"}""".formatted(status)), 200, "/api/applications/" + applicationId + "/status");
    }

    private String statusOf(String applicant, long applicationId) throws Exception {
        for (JsonNode item : dataOf(send(get("/api/applications/mine?size=100"), applicant)).get("content")) {
            if (item.get("id").asLong() == applicationId) {
                return item.get("status").asString();
            }
        }
        throw new AssertionError("La postulación " + applicationId + " no aparece en «mis postulaciones»");
    }

    @Test
    void closingTheOfferClosesTheOpenApplicationsAndKeepsTheOnesWithAnOutcome() throws Exception {
        Scenario scenario = activeOffer();
        String[] applicants = new String[4];
        long[] applications = new long[4];
        for (int index = 0; index < applicants.length; index++) {
            applicants[index] = tokenOf(verifiedAccount());
            applications[index] = apply(applicants[index], scenario.offerId()).get("id").asLong();
        }
        setStatus(scenario.employer(), applications[1], "IN_REVIEW");
        setStatus(scenario.employer(), applications[2], "ACCEPTED");
        setStatus(scenario.employer(), applications[3], "REJECTED");
        String path = "/api/offers/" + scenario.offerId() + "/close";

        expectOk(send(post(path), scenario.employer()), 200, path)
                .andExpect(jsonPath("$.data.status").value("CLOSED"));

        assertThat(statusOf(applicants[0], applications[0])).isEqualTo("CLOSED");
        assertThat(statusOf(applicants[1], applications[1])).isEqualTo("CLOSED");
        assertThat(statusOf(applicants[2], applications[2])).isEqualTo("ACCEPTED");
        assertThat(statusOf(applicants[3], applications[3])).isEqualTo("REJECTED");
        JsonNode forOffer = dataOf(send(get("/api/offers/" + scenario.offerId() + "/applications?size=100"),
                scenario.employer())).get("content");
        assertThat(forOffer).extracting(item -> item.get("status").asString())
                .containsExactlyInAnyOrder("CLOSED", "CLOSED", "ACCEPTED", "REJECTED");
    }

    @Test
    void theApplicationsOfOtherOffersAreNotClosed() throws Exception {
        Scenario closing = activeOffer();
        Scenario other = activeOffer();
        String applicant = tokenOf(verifiedAccount());
        long closedApplication = apply(applicant, closing.offerId()).get("id").asLong();
        long untouched = apply(applicant, other.offerId()).get("id").asLong();

        json(post("/api/offers/" + closing.offerId() + "/close"), closing.employer(), "{}");

        assertThat(statusOf(applicant, closedApplication)).isEqualTo("CLOSED");
        assertThat(statusOf(applicant, untouched)).isEqualTo("SUBMITTED");
    }

    @Test
    void aCloseThatTheOfferRejectsLeavesItsApplicationsOpen() throws Exception {
        Scenario scenario = activeOffer();
        String applicant = tokenOf(verifiedAccount());
        long applicationId = apply(applicant, scenario.offerId()).get("id").asLong();
        json(patch("/api/admin/offers/" + scenario.offerId() + "/moderation?action=HIDE"), scenario.admin(), """
                {"reason":"Oferta oculta"}""");
        String path = "/api/offers/" + scenario.offerId() + "/close";

        expectError(send(post(path), scenario.employer()), 409, "OFFER_STATE_INVALID", path);

        assertThat(statusOf(applicant, applicationId)).isEqualTo("SUBMITTED");
    }

    @Test
    void theCompanyCannotSetClosedByHandNorChangeAClosedApplication() throws Exception {
        Scenario scenario = activeOffer();
        String applicant = tokenOf(verifiedAccount());
        long applicationId = apply(applicant, scenario.offerId()).get("id").asLong();
        String path = "/api/applications/" + applicationId + "/status";

        expectError(json(patch(path), scenario.employer(), """
                {"status":"CLOSED"}"""), 409, "APPLICATION_STATUS_INVALID", path);
        assertThat(statusOf(applicant, applicationId)).isEqualTo("SUBMITTED");

        json(post("/api/offers/" + scenario.offerId() + "/close"), scenario.employer(), "{}");
        for (String status : new String[] {"IN_REVIEW", "ACCEPTED", "REJECTED", "CLOSED"}) {
            expectError(json(patch(path), scenario.employer(), """
                    {"status":"%s"}""".formatted(status)), 409, "APPLICATION_STATUS_INVALID", path);
        }
        assertThat(statusOf(applicant, applicationId)).isEqualTo("CLOSED");
    }

    @Test
    void theVerifiedCompanyStillGetsTheContactOfAClosedApplication() throws Exception {
        Scenario scenario = activeOffer();
        String employer = verifiedCompanyToken(scenario);
        String applicantPhone = verifiedAccount();
        long applicationId = apply(tokenOf(applicantPhone), scenario.offerId()).get("id").asLong();
        json(post("/api/offers/" + scenario.offerId() + "/close"), employer, "{}");
        String path = "/api/applications/" + applicationId + "/contact";

        expectOk(send(get(path), employer), 200, path)
                .andExpect(jsonPath("$.data.phone").value(applicantPhone))
                .andExpect(jsonPath("$.data.whatsappUrl").value(org.hamcrest.Matchers.startsWith("https://wa.me/")));
    }

    // ---- ofertas inactivadas por la revocación de la verificación de la empresa ---------------------------

    @Test
    void applyingToAnInactiveOfferIs409OfferNotAvailable() throws Exception {
        Scenario scenario = activeOffer();
        jdbc.update("update job_offers set status = 'INACTIVE' where id = ?", scenario.offerId());

        expectError(json(post("/api/applications"), tokenOf(verifiedAccount()), """
                {"offerId":%d}""".formatted(scenario.offerId())), 409, "OFFER_NOT_AVAILABLE", "/api/applications");
    }

    // ---- una cuenta de empresa no se postula --------------------------------------------------------------

    @Test
    void anEmployerAccountCannotApplyToAnotherCompanysOffer() throws Exception {
        Scenario scenario = activeOffer();
        String employer = tokenOf(employerAccount());

        expectError(json(post("/api/applications"), employer, """
                {"offerId":%d}""".formatted(scenario.offerId())), 403, "EMPLOYER_CANNOT_APPLY", "/api/applications")
                .andExpect(jsonPath("$.data").value((Object) null));
        expectOk(send(get("/api/applications/mine"), employer), 200, "/api/applications/mine")
                .andExpect(jsonPath("$.data.content").isEmpty());
    }

    @Test
    void theRoleIsReadFromTheAccountSoATokenIssuedBeforeVerifyingTheCompanyIsRejectedToo() throws Exception {
        Scenario scenario = activeOffer();
        String phone = verifiedAccount();
        String tokenBeforeVerifying = tokenOf(phone);
        jdbc.update("insert into account_roles (account_id, role) select id, 'EMPLOYER' from user_accounts where phone = ?",
                phone);

        expectError(json(post("/api/applications"), tokenBeforeVerifying, """
                {"offerId":%d}""".formatted(scenario.offerId())), 403, "EMPLOYER_CANNOT_APPLY", "/api/applications");
    }

    @Test
    void theSameAccountAppliesAgainOnceItsVerificationIsRevoked() throws Exception {
        Scenario scenario = activeOffer();
        String phone = verifiedAccount();
        String token = tokenOf(phone);
        long verificationId = dataOf(json(post("/api/me/company-verification"), token, """
                {"companyName":"Empresa que se postula","taxId":"900765432","checkDigit":"1"}""")).get("id").asLong();
        json(patch("/api/admin/company-verifications/" + verificationId), scenario.admin(), """
                {"approved":true,"reason":"Documentos válidos"}""");

        expectError(json(post("/api/applications"), token, """
                {"offerId":%d}""".formatted(scenario.offerId())), 403, "EMPLOYER_CANNOT_APPLY", "/api/applications");
        json(patch("/api/admin/company-verifications/" + verificationId + "/revocation"), scenario.admin(), """
                {"reason":"El NIT resultó falso"}""");

        expectOk(json(post("/api/applications"), token, """
                {"offerId":%d}""".formatted(scenario.offerId())), 201, "/api/applications")
                .andExpect(jsonPath("$.data.status").value("SUBMITTED"));
    }

    @Test
    void theOwnerKeepsGettingTheOwnOfferErrorAndNotTheEmployerOne() throws Exception {
        Scenario scenario = activeOffer();

        expectError(json(post("/api/applications"), scenario.employer(), """
                {"offerId":%d}""".formatted(scenario.offerId())), 409, "CANNOT_APPLY_TO_OWN_OFFER", "/api/applications");
    }

    // ---- filtro por oferta de las postulaciones propias ---------------------------------------------------

    @Test
    void ownApplicationsCanBeFilteredByOffer() throws Exception {
        Scenario first = activeOffer();
        Scenario second = activeOffer();
        String applicant = tokenOf(verifiedAccount());
        long firstApplication = apply(applicant, first.offerId()).get("id").asLong();
        apply(applicant, second.offerId());

        expectOk(send(get("/api/applications/mine?offerId=" + first.offerId()), applicant), 200,
                "/api/applications/mine")
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(firstApplication))
                .andExpect(jsonPath("$.data.content[0].offerId").value(first.offerId()))
                .andExpect(jsonPath("$.data.page.totalElements").value(1));
        expectOk(send(get("/api/applications/mine"), applicant), 200, "/api/applications/mine")
                .andExpect(jsonPath("$.data.page.totalElements").value(2));
    }

    @Test
    void theFilterIsAnEmptyPageWhenThePersonNeverApplied() throws Exception {
        Scenario scenario = activeOffer();

        expectOk(send(get("/api/applications/mine?offerId=" + scenario.offerId()), tokenOf(verifiedAccount())), 200,
                "/api/applications/mine")
                .andExpect(jsonPath("$.data.content").isEmpty())
                .andExpect(jsonPath("$.data.page.totalElements").value(0));
    }

    @Test
    void anInvalidOfferIdFilterIs400AndNoSessionIs401() throws Exception {
        String applicant = tokenOf(verifiedAccount());

        expectError(send(get("/api/applications/mine?offerId=abc"), applicant), 400, "INVALID_PARAMETER",
                "/api/applications/mine");
        expectError(send(get("/api/applications/mine?offerId=0"), applicant), 400, "INVALID_PARAMETER",
                "/api/applications/mine").andExpect(jsonPath("$.details[0].field").value("offerId"));
        expectError(send(get("/api/applications/mine?offerId=1"), null), 401, "UNAUTHENTICATED",
                "/api/applications/mine");
    }

    // ---- reglas del servidor que fija la interfaz ---------------------------------------------------------

    @Test
    void applyingAgainIs409EvenWhenTheApplicationWasAccepted() throws Exception {
        Scenario scenario = activeOffer();
        String applicant = tokenOf(verifiedAccount());
        long applicationId = apply(applicant, scenario.offerId()).get("id").asLong();
        setStatus(scenario.employer(), applicationId, "ACCEPTED");

        expectError(json(post("/api/applications"), applicant, """
                {"offerId":%d}""".formatted(scenario.offerId())), 409, "ALREADY_APPLIED", "/api/applications");
    }

    @Test
    void applyingToAClosedOfferIs409OfferNotAvailable() throws Exception {
        Scenario scenario = activeOffer();
        json(post("/api/offers/" + scenario.offerId() + "/close"), scenario.employer(), "{}");

        expectError(json(post("/api/applications"), tokenOf(verifiedAccount()), """
                {"offerId":%d}""".formatted(scenario.offerId())), 409, "OFFER_NOT_AVAILABLE", "/api/applications");
    }
}
