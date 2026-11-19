package co.brandon.bolsatrabajo.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import co.brandon.bolsatrabajo.ApiContractIntegrationTest;
import tools.jackson.databind.JsonNode;

/** Contrato de éxito de {@code /api/auth/**} y {@code /api/me}: estado de cabecera y los seis campos del sobre. */
class AuthContractTest extends ApiContractIntegrationTest {
    @Test
    void registerIs201WithOnlyTheAccountStatusInData() throws Exception {
        String phone = newPhone();

        ResultActions result = json(post("/api/auth/register"), null, """
                {"fullName":"Ana Torres","phone":"%s","password":"%s","termsAccepted":true}"""
                .formatted(phone, PASSWORD));

        expectOk(result, 201, "/api/auth/register")
                .andExpect(jsonPath("$.data.status").value("PENDING_VERIFICATION"))
                .andExpect(jsonPath("$.data.message").doesNotExist());
        JsonNode data = dataOf(result);
        assertThat(data.propertyNames()).containsExactly("status");
    }

    @Test
    void verifyPhoneIs200WithNullData() throws Exception {
        String phone = newPhone();
        register(phone);

        expectOk(json(post("/api/auth/verify-phone"), null, """
                {"phone":"%s","code":"%s"}""".formatted(phone, lastCodeSentTo(phone))), 200, "/api/auth/verify-phone")
                .andExpect(jsonPath("$.data").value((Object) null))
                .andExpect(jsonPath("$.message").doesNotExist());
    }

    @Test
    void resendVerificationIs200WithNullData() throws Exception {
        expectOk(json(post("/api/auth/resend-verification"), null, """
                {"phone":"%s"}""".formatted(newPhone())), 200, "/api/auth/resend-verification")
                .andExpect(jsonPath("$.data").value((Object) null));
    }

    @Test
    void loginAndRefreshAre200WithTheTokenPairInData() throws Exception {
        String phone = verifiedAccount();

        ResultActions login = json(post("/api/auth/login"), null, """
                {"phone":"%s","password":"%s"}""".formatted(phone, PASSWORD));
        expectOk(login, 200, "/api/auth/login")
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty());

        ResultActions refresh = json(post("/api/auth/refresh"), null, """
                {"refreshToken":"%s"}""".formatted(dataOf(login).get("refreshToken").asString()));
        expectOk(refresh, 200, "/api/auth/refresh")
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty());
    }

    @Test
    void logoutIs200WithNullData() throws Exception {
        JsonNode tokens = login(verifiedAccount());

        expectOk(json(post("/api/auth/logout"), null, """
                {"refreshToken":"%s"}""".formatted(tokens.get("refreshToken").asString())), 200, "/api/auth/logout")
                .andExpect(jsonPath("$.data").value((Object) null));
    }

    @Test
    void recoveryStartAndConfirmAre200WithNullData() throws Exception {
        String phone = verifiedAccount();

        expectOk(json(post("/api/auth/recovery"), null, """
                {"phone":"%s"}""".formatted(phone)), 200, "/api/auth/recovery")
                .andExpect(jsonPath("$.data").value((Object) null));

        expectOk(json(post("/api/auth/recovery/confirm"), null, """
                {"phone":"%s","code":"%s","newPassword":"otra-clave-segura-123"}"""
                .formatted(phone, lastCodeSentTo(phone))), 200, "/api/auth/recovery/confirm")
                .andExpect(jsonPath("$.data").value((Object) null));
    }

    @Test
    void currentAccountIncludesNumericIdAndRoles() throws Exception {
        String token = tokenOf(verifiedAccount());

        ResultActions result = send(get("/api/me"), token);

        expectOk(result, 200, "/api/me")
                .andExpect(jsonPath("$.data.id").isNumber())
                .andExpect(jsonPath("$.data.roles").isArray())
                .andExpect(jsonPath("$.data.roles[0]").value("USER"))
                .andExpect(jsonPath("$.data.fullName").value("Ana Torres"))
                .andExpect(jsonPath("$.data.phoneVerified").value(true))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    @Test
    void updatingTheProfileReturnsTheSameAccountObject() throws Exception {
        String token = tokenOf(verifiedAccount());

        ResultActions result = json(patch("/api/me"), token, """
                {"fullName":"Nombre Nuevo"}""");

        expectOk(result, 200, "/api/me")
                .andExpect(jsonPath("$.data.fullName").value("Nombre Nuevo"))
                .andExpect(jsonPath("$.data.id").isNumber())
                .andExpect(jsonPath("$.data.roles").isArray());
        JsonNode updated = dataOf(result);
        JsonNode current = dataOf(send(get("/api/me"), token));
        assertThat(updated).isEqualTo(current);
    }

    @Test
    void currentAccountWithoutSessionIs401() throws Exception {
        expectError(send(get("/api/me"), null), 401, "UNAUTHENTICATED", "/api/me");
    }

    // ---- POST /api/auth/refresh: errores y sesión privilegiada ------------------------------------------

    private ResultActions refresh(String refreshToken) throws Exception {
        return json(post("/api/auth/refresh"), null, """
                {"refreshToken":"%s"}""".formatted(refreshToken));
    }

    /** Una cuenta verificada con el rol dado; devuelve su teléfono. */
    private String accountWithRole(String role) throws Exception {
        String phone = verifiedAccount();
        jdbc.update("insert into account_roles (account_id, role) select id, ? from user_accounts where phone = ?",
                role, phone);
        return phone;
    }

    private long accountId(String phone) {
        return jdbc.queryForObject("select id from user_accounts where phone = ?", Long.class, phone);
    }

    @Test
    void refreshWithAnUnknownCredentialIs401InvalidRefreshToken() throws Exception {
        expectError(refresh("desconocido"), 401, "INVALID_REFRESH_TOKEN", "/api/auth/refresh");
    }

    @Test
    void refreshWithARevokedCredentialIs401InvalidRefreshToken() throws Exception {
        JsonNode tokens = login(verifiedAccount());
        refresh(tokens.get("refreshToken").asString()).andExpect(status().isOk());

        expectError(refresh(tokens.get("refreshToken").asString()), 401, "INVALID_REFRESH_TOKEN", "/api/auth/refresh");
    }

    @Test
    void refreshWithAnInvalidBodyIs400ValidationFailedWithDetails() throws Exception {
        for (String body : new String[] {"{}", "{\"refreshToken\":\"\"}", "{\"refreshToken\":\"" + "x".repeat(257) + "\"}"}) {
            expectError(json(post("/api/auth/refresh"), null, body), 400, "VALIDATION_FAILED", "/api/auth/refresh")
                    .andExpect(jsonPath("$.details[0].field").value("refreshToken"))
                    .andExpect(jsonPath("$.details[0].code").isNotEmpty())
                    .andExpect(jsonPath("$.details[0].msg").isNotEmpty());
        }
    }

    @Test
    void privilegedSessionGetsAFifteenMinuteCredentialAndRenewsWhileActive() throws Exception {
        String phone = accountWithRole("ADMIN");
        JsonNode tokens = login(phone);

        long idleSeconds = jdbc.queryForObject("select extract(epoch from expires_at - created_at) from refresh_tokens "
                + "where subject = ?", Long.class, String.valueOf(accountId(phone)));
        org.assertj.core.api.Assertions.assertThat(idleSeconds).isEqualTo(15 * 60);

        expectOk(refresh(tokens.get("refreshToken").asString()), 200, "/api/auth/refresh")
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty());
    }

    @Test
    void privilegedSessionIsRejectedAfterTheIdleTimeout() throws Exception {
        String phone = accountWithRole("MODERATOR");
        JsonNode tokens = login(phone);
        jdbc.update("update refresh_tokens set created_at = now() - interval '16 minutes', "
                + "expires_at = now() - interval '1 minute' where subject = ?", String.valueOf(accountId(phone)));

        expectError(refresh(tokens.get("refreshToken").asString()), 401, "INVALID_REFRESH_TOKEN", "/api/auth/refresh");
    }

    @Test
    void privilegedSessionIsRejectedAfterTheAbsoluteCapEvenWithContinuousActivity() throws Exception {
        String phone = accountWithRole("ADMIN");
        JsonNode tokens = login(phone);
        jdbc.update("update refresh_tokens set session_started_at = now() - interval '9 hours' where subject = ?",
                String.valueOf(accountId(phone)));

        expectError(refresh(tokens.get("refreshToken").asString()), 401, "INVALID_REFRESH_TOKEN", "/api/auth/refresh");
    }

    @Test
    void renewalKeepsTheOriginalSessionStart() throws Exception {
        String phone = accountWithRole("ADMIN");
        JsonNode tokens = login(phone);
        jdbc.update("update refresh_tokens set session_started_at = now() - interval '3 hours' where subject = ?",
                String.valueOf(accountId(phone)));
        Long before = jdbc.queryForObject("select extract(epoch from session_started_at)::bigint from refresh_tokens "
                + "where subject = ?", Long.class, String.valueOf(accountId(phone)));

        refresh(tokens.get("refreshToken").asString()).andExpect(status().isOk());

        List<Long> after = jdbc.queryForList("select extract(epoch from session_started_at)::bigint from refresh_tokens "
                + "where subject = ?", Long.class, String.valueOf(accountId(phone)));
        org.assertj.core.api.Assertions.assertThat(after).hasSize(2).containsOnly(before);
    }

    @Test
    void nonPrivilegedSessionKeepsTheSevenDayCredential() throws Exception {
        String phone = verifiedAccount();
        login(phone);

        long seconds = jdbc.queryForObject("select extract(epoch from expires_at - created_at) from refresh_tokens "
                + "where subject = ?", Long.class, String.valueOf(accountId(phone)));
        org.assertj.core.api.Assertions.assertThat(seconds).isEqualTo(7 * 24 * 3600);
    }

    @Test
    void invalidBodiesKeepTheEnvelopeWithFieldDetails() throws Exception {
        expectError(json(post("/api/auth/logout"), null, "{}"), 400, "VALIDATION_FAILED", "/api/auth/logout")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0].field").value("refreshToken"))
                .andExpect(jsonPath("$.details[0].msg").isNotEmpty());
    }
}
