package co.brandon.bolsatrabajo.common.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import co.brandon.bolsatrabajo.ApiContractIntegrationTest;
import co.brandon.bolsatrabajo.auth.application.PhoneVerificationSender;
import co.brandon.bolsatrabajo.auth.application.PhoneVerificationService;
import co.brandon.bolsatrabajo.auth.domain.VerificationPurpose;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Contrato de errores de punta a punta: cada endpoint existente responde sus fallos con el cuerpo único, el
 * estado correcto y el {@code code} estable del catálogo, contra la aplicación completa y un PostgreSQL real.
 */
class ErrorEndpointsContractTest extends ApiContractIntegrationTest {
    // ---- auth y cuenta ------------------------------------------------------------------------------------

    @Test
    void registeringAnExistingPhoneIs409() throws Exception {
        String phone = newPhone();
        register(phone);

        expectError(json(post("/api/auth/register"), null, """
                {"fullName":"Otra Persona","phone":"%s","password":"%s","termsAccepted":true}"""
                .formatted(phone, PASSWORD)), 409, "PHONE_ALREADY_REGISTERED", "/api/auth/register");
    }

    @Test
    void registeringWithAnEmptyBodyListsEveryInvalidField() throws Exception {
        expectError(json(post("/api/auth/register"), null, "{}"), 400, "VALIDATION_FAILED", "/api/auth/register")
                .andExpect(jsonPath("$.details[?(@.field=='fullName')].code").value("NOT_BLANK"))
                .andExpect(jsonPath("$.details[?(@.field=='phone')].code").value("NOT_BLANK"))
                .andExpect(jsonPath("$.details[?(@.field=='password')].code").value("NOT_BLANK"))
                .andExpect(jsonPath("$.details[?(@.field=='termsAccepted')].code").value("NOT_NULL"));
    }

    @Test
    void registeringWithoutAcceptingTheTermsIs400() throws Exception {
        expectError(json(post("/api/auth/register"), null, """
                {"fullName":"Ana Torres","phone":"%s","password":"%s","termsAccepted":false}"""
                .formatted(newPhone(), PASSWORD)), 400, "VALIDATION_FAILED", "/api/auth/register")
                .andExpect(jsonPath("$.details[0].field").value("termsAccepted"))
                .andExpect(jsonPath("$.details[0].code").value("ASSERT_TRUE"));
    }

    @Test
    void loginWithWrongCredentialsIs401WithoutRevealingWhichOneFailed() throws Exception {
        String phone = verifiedAccount();

        expectError(json(post("/api/auth/login"), null, """
                {"phone":"%s","password":"incorrecta-123456"}""".formatted(phone)),
                401, "INVALID_CREDENTIALS", "/api/auth/login");
        expectError(json(post("/api/auth/login"), null, """
                {"phone":"+573990000000","password":"incorrecta-123456"}"""),
                401, "INVALID_CREDENTIALS", "/api/auth/login");
    }

    @Test
    void wrongVerificationCodeIs400() throws Exception {
        String phone = newPhone();
        register(phone);
        String wrong = lastCodeSentTo(phone).equals("000000") ? "111111" : "000000";

        expectError(json(post("/api/auth/verify-phone"), null, """
                {"phone":"%s","code":"%s"}""".formatted(phone, wrong)),
                400, "VERIFICATION_CODE_INVALID", "/api/auth/verify-phone");
    }

    @Test
    void failedVerificationAttemptIsCommittedWhenTheServiceRunsInItsOwnTransaction() throws Exception {
        String phone = newPhone();
        register(phone);
        String wrong = lastCodeSentTo(phone).equals("000000") ? "111111" : "000000";

        assertThatThrownBy(() -> verification.verify(phone, VerificationPurpose.PHONE_VERIFICATION, wrong))
                .satisfies(ApiErrorAssertions.code(ErrorCode.VERIFICATION_CODE_INVALID));

        // noRollbackFor = ApiException: el error no revierte el conteo del intento fallido.
        assertThat(jdbc.queryForObject("select attempt_count from verification_codes where phone = ?",
                Integer.class, phone)).isEqualTo(1);
    }

    @Test
    void askingForAnotherCodeTooSoonIs429() throws Exception {
        String phone = newPhone();
        register(phone);

        expectError(json(post("/api/auth/resend-verification"), null, """
                {"phone":"%s"}""".formatted(phone)),
                429, "VERIFICATION_RESEND_WAIT", "/api/auth/resend-verification");
    }

    @Test
    void unknownRefreshTokenIs401() throws Exception {
        expectError(json(post("/api/auth/refresh"), null, """
                {"refreshToken":"no-existe"}"""), 401, "INVALID_REFRESH_TOKEN", "/api/auth/refresh");
    }

    @Test
    void reusingARotatedRefreshTokenIs401AndRevokesTheWholeSessionEvenThoughTheRequestFailed() throws Exception {
        String phone = verifiedAccount();
        JsonNode first = login(phone);
        String rotated = json(post("/api/auth/refresh"), null, """
                {"refreshToken":"%s"}""".formatted(first.get("refreshToken").asString()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String second = objectMapper.readTree(rotated).get("data").get("refreshToken").asString();

        expectError(json(post("/api/auth/refresh"), null, """
                {"refreshToken":"%s"}""".formatted(first.get("refreshToken").asString())),
                401, "INVALID_REFRESH_TOKEN", "/api/auth/refresh");

        // La revocación hecha antes del error se confirmó: el token vigente ya no sirve.
        expectError(json(post("/api/auth/refresh"), null, """
                {"refreshToken":"%s"}""".formatted(second)), 401, "INVALID_REFRESH_TOKEN", "/api/auth/refresh");
    }

    @Test
    void protectedRouteWithoutTokenIs401() throws Exception {
        expectError(send(get("/api/me"), null), 401, "UNAUTHENTICATED", "/api/me");
    }

    @Test
    void secondCompanyVerificationRequestIs409() throws Exception {
        String token = tokenOf(verifiedAccount());
        String body = """
                {"companyName":"Comercial del Valle","taxId":"900123456","checkDigit":"7"}""";
        json(post("/api/me/company-verification"), token, body).andExpect(status().isCreated());

        expectError(json(post("/api/me/company-verification"), token, body),
                409, "VERIFICATION_REQUEST_ACTIVE", "/api/me/company-verification");
    }

    @Test
    void invalidCompanyVerificationBodyIs400WithFieldDetails() throws Exception {
        String token = tokenOf(verifiedAccount());

        expectError(json(post("/api/me/company-verification"), token, """
                {"companyName":"","taxId":"!","checkDigit":"x"}"""), 400, "VALIDATION_FAILED", "/api/me/company-verification")
                .andExpect(jsonPath("$.details.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2)));
    }

    // ---- ofertas, categorías y perfiles -------------------------------------------------------------------

    @Test
    void missingOfferIs404() throws Exception {
        expectError(send(get("/api/offers/999999999"), null), 404, "OFFER_NOT_FOUND", "/api/offers/999999999");
    }

    @Test
    void nonNumericOfferIdIs400() throws Exception {
        expectError(send(get("/api/offers/abc"), null), 400, "INVALID_PARAMETER", "/api/offers/abc")
                .andExpect(jsonPath("$.details[0].field").value("offerId"));
    }

    @Test
    void unknownSortOnOffersIs400NotAServerError() throws Exception {
        expectError(send(get("/api/offers?sort=zzz"), null), 400, "INVALID_PARAMETER", "/api/offers")
                .andExpect(jsonPath("$.details[0].field").value("sort"));
    }

    @Test
    void invalidPaginationOnOffersIs400() throws Exception {
        expectError(send(get("/api/offers?page=-1"), null), 400, "INVALID_PARAMETER", "/api/offers");
        expectError(send(get("/api/offers?size=abc"), null), 400, "INVALID_PARAMETER", "/api/offers");
    }

    @Test
    void invalidOfferBodyIs400WithFieldDetails() throws Exception {
        String token = tokenOf(verifiedAccount());

        expectError(json(post("/api/offers"), token, "{}"), 400, "VALIDATION_FAILED", "/api/offers")
                .andExpect(jsonPath("$.details[?(@.field=='title')].code").value("NOT_BLANK"))
                .andExpect(jsonPath("$.details[?(@.field=='type')].code").value("NOT_NULL"));
    }

    @Test
    void unknownCategoryWhenPublishingIs400() throws Exception {
        String token = tokenOf(verifiedAccount());

        expectError(json(post("/api/offers"), token, """
                {"type":"JOB","categoryId":999999,"title":"Auxiliar","description":"Descripción",
                 "responsibilities":"Atender","municipality":"Puerto Asís"}"""),
                400, "CATEGORY_UNAVAILABLE", "/api/offers");
    }

    @Test
    void editingSomeoneElsesOrMissingOfferIs404() throws Exception {
        String token = tokenOf(verifiedAccount());

        expectError(json(patch("/api/offers/999999999"), token, """
                {"type":"JOB","categoryId":1,"title":"Auxiliar","description":"Descripción",
                 "responsibilities":"Atender","municipality":"Puerto Asís"}"""),
                404, "OFFER_NOT_FOUND", "/api/offers/999999999");
    }

    @Test
    void unknownSortOnProfilesIs400() throws Exception {
        String token = tokenOf(verifiedAccount());

        expectError(send(get("/api/profiles?sort=zzz"), token), 400, "INVALID_PARAMETER", "/api/profiles");
    }

    @Test
    void unknownProfileFilterValuesAre400OnThatParameter() throws Exception {
        String token = tokenOf(verifiedAccount());

        expectError(send(get("/api/profiles?experienceRanges=MUCHOS"), token), 400, "INVALID_PARAMETER", "/api/profiles")
                .andExpect(jsonPath("$.details[0].field").value("experienceRanges"));
        expectError(send(get("/api/profiles?skillTypes=NINGUNO"), token), 400, "INVALID_PARAMETER", "/api/profiles")
                .andExpect(jsonPath("$.details[0].field").value("skillTypes"));
    }

    @Test
    void profileFiltersWithoutASessionAre401() throws Exception {
        expectError(send(get("/api/profiles?skillTypes=BEAUTY&experienceRanges=OVER_FIVE"), null), 401,
                "UNAUTHENTICATED", "/api/profiles");
    }

    @Test
    void commonUserCannotUseAdminCategories() throws Exception {
        String token = tokenOf(verifiedAccount());

        expectError(send(get("/api/admin/categories"), token), 403, "ACCESS_DENIED", "/api/admin/categories")
                .andExpect(jsonPath("$.details").isEmpty());
    }

    // ---- postulaciones ------------------------------------------------------------------------------------

    @Test
    void applyingToAMissingOfferIs404() throws Exception {
        String token = tokenOf(verifiedAccount());

        expectError(json(post("/api/applications"), token, """
                {"offerId":999999999}"""), 404, "OFFER_NOT_FOUND", "/api/applications");
    }

    @Test
    void applyingWithoutAnOfferIdIs400() throws Exception {
        String token = tokenOf(verifiedAccount());

        expectError(json(post("/api/applications"), token, "{}"), 400, "VALIDATION_FAILED", "/api/applications")
                .andExpect(jsonPath("$.details[0].field").value("offerId"));
    }

    @Test
    void listingApplicantsOfAMissingOfferIs404() throws Exception {
        String token = tokenOf(verifiedAccount());

        expectError(send(get("/api/offers/999999999/applications"), token),
                404, "OFFER_NOT_FOUND", "/api/offers/999999999/applications");
    }

    @Test
    void revealingContactWithoutAVerifiedCompanyIs403() throws Exception {
        String token = tokenOf(verifiedAccount());

        expectError(send(get("/api/applications/999999999/contact"), token),
                403, "VERIFIED_COMPANY_REQUIRED", "/api/applications/999999999/contact");
    }

    @Test
    void changingTheStatusOfAMissingApplicationIs404() throws Exception {
        String token = tokenOf(verifiedAccount());

        expectError(json(patch("/api/applications/999999999/status"), token, """
                {"status":"IN_REVIEW"}"""), 404, "APPLICATION_NOT_FOUND", "/api/applications/999999999/status");
    }

    @Test
    void invalidApplicationStatusValueIs400() throws Exception {
        String token = tokenOf(verifiedAccount());

        expectError(json(patch("/api/applications/1/status"), token, """
                {"status":"NOPE"}"""), 400, "MALFORMED_REQUEST", "/api/applications/1/status");
    }

    // ---- reportes y moderación ----------------------------------------------------------------------------

    @Test
    void reportingAMissingOfferIs404() throws Exception {
        String token = tokenOf(verifiedAccount());

        expectError(json(post("/api/reports"), token, """
                {"targetType":"OFFER","targetId":999999999,"category":"SPAM"}"""),
                404, "REPORTED_OFFER_NOT_FOUND", "/api/reports");
    }

    @Test
    void invalidReportBodyIs400() throws Exception {
        String token = tokenOf(verifiedAccount());

        expectError(json(post("/api/reports"), token, "{}"), 400, "VALIDATION_FAILED", "/api/reports")
                .andExpect(jsonPath("$.details[?(@.field=='targetType')].code").value("NOT_NULL"));
    }

    @Test
    void commonUserCannotUseTheModerationQueue() throws Exception {
        String token = tokenOf(verifiedAccount());

        expectError(send(get("/api/admin/reports"), token), 403, "ACCESS_DENIED", "/api/admin/reports");
    }

    @Test
    void resolvingAMissingReportIs404() throws Exception {
        String token = adminToken();

        expectError(json(patch("/api/admin/reports/999999999/resolution"), token, """
                {"decision":"RESOLVE","reason":"Motivo"}"""),
                404, "REPORT_NOT_FOUND", "/api/admin/reports/999999999/resolution");
    }

    @Test
    void unknownReportDecisionIs400() throws Exception {
        String token = adminToken();

        expectError(json(patch("/api/admin/reports/999999999/resolution"), token, """
                {"decision":"MAYBE","reason":"Motivo"}"""),
                400, "REPORT_DECISION_INVALID", "/api/admin/reports/999999999/resolution");
    }

    @Test
    void suspendingAMissingAccountIs404() throws Exception {
        String token = adminToken();

        expectError(json(patch("/api/admin/accounts/999999999/suspension"), token, """
                {"suspendedUntil":null,"reason":"Motivo"}"""),
                404, "ACCOUNT_NOT_FOUND", "/api/admin/accounts/999999999/suspension");
    }

    @Test
    void suspensionWithoutAReasonIs400WithFieldDetails() throws Exception {
        String token = adminToken();

        expectError(json(patch("/api/admin/accounts/999999999/suspension"), token, "{}"),
                400, "VALIDATION_FAILED", "/api/admin/accounts/999999999/suspension")
                .andExpect(jsonPath("$.details[0].field").value("reason"));
    }

    @Test
    void unknownRouteIs404WithTheUniqueBody() throws Exception {
        String token = tokenOf(verifiedAccount());

        expectError(send(get("/api/does-not-exist"), token), 404, "RESOURCE_NOT_FOUND", "/api/does-not-exist");
    }
}
