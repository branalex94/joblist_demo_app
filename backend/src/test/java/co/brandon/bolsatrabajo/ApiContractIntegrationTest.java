package co.brandon.bolsatrabajo;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import co.brandon.bolsatrabajo.auth.application.PhoneVerificationSender;
import co.brandon.bolsatrabajo.auth.application.PhoneVerificationService;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Base de las pruebas de contrato de punta a punta: aplicación completa sobre un PostgreSQL real, con ayudas para
 * crear cuentas y sesiones, y aserciones del sobre {@code ApiResponse} de éxito y de error. Cada prueba usa
 * teléfonos propios y esta clase los limpia al terminar.
 */
@AutoConfigureMockMvc
public abstract class ApiContractIntegrationTest extends PostgresIntegrationTest {
    protected static final String PASSWORD = "clave-correcta-123";
    private static final AtomicInteger SEQUENCE = new AtomicInteger(Math.abs((int) (System.nanoTime() % 90_000_000)));
    private static final String TIMESTAMP_PATTERN = "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d{3})?Z";

    @MockitoBean protected PhoneVerificationSender sender;
    @Autowired protected MockMvc mockMvc;
    @Autowired protected ObjectMapper objectMapper;
    @Autowired protected JdbcTemplate jdbc;
    @Autowired protected PhoneVerificationService verification;

    protected final List<String> phones = new ArrayList<>();
    protected final List<Long> categoryIds = new ArrayList<>();

    @AfterEach
    void cleanUpAccounts() {
        for (String phone : phones) {
            for (Long id : jdbc.queryForList("select id from user_accounts where phone = ?", Long.class, phone)) {
                String owned = "select id from job_offers where author_id = " + id;
                jdbc.update("delete from job_applications where applicant_id = ? or offer_id in (" + owned + ")", id);
                jdbc.update("delete from offer_contact_reveals where viewer_id = ? or offer_id in (" + owned + ")", id);
                jdbc.update("delete from moderation_reports where reporter_id = ? or (target_type = 'USER' and target_id = ?)"
                        + " or (target_type = 'OFFER' and target_id in (" + owned + "))", id, id);
                jdbc.update("delete from moderation_appeals where appellant_id = ?", id);
                jdbc.update("delete from moderation_actions where actor_id = ? or (target_type = 'OFFER' and target_id in ("
                        + "select cast(id as varchar) from job_offers where author_id = " + id + "))", String.valueOf(id));
                jdbc.update("delete from job_seeker_profile_skill_types where profile_id in (select id from job_seeker_profiles where account_id = ?)", id);
                jdbc.update("delete from job_seeker_profiles where account_id = ?", id);
                jdbc.update("delete from job_offers where author_id = ?", id);
                jdbc.update("delete from moderation_notices where recipient_id = ?", id);
                jdbc.update("delete from moderation_actions where target_type = 'USER' and target_id = ?",
                        String.valueOf(id));
                jdbc.update("delete from refresh_tokens where subject = ?", String.valueOf(id));
                jdbc.update("delete from company_verifications where account_id = ?", id);
                jdbc.update("delete from account_roles where account_id = ?", id);
                jdbc.update("delete from user_accounts where id = ?", id);
            }
            jdbc.update("delete from verification_codes where phone = ?", phone);
        }
        phones.clear();
        for (Long categoryId : categoryIds) {
            jdbc.update("delete from offer_categories where id = ?", categoryId);
        }
        categoryIds.clear();
    }

    // ---- ayudas -------------------------------------------------------------------------------------------

    protected String newPhone() {
        String phone = "+5731" + "%08d".formatted(SEQUENCE.incrementAndGet() % 100_000_000);
        phones.add(phone);
        return phone;
    }

    protected ResultActions json(MockHttpServletRequestBuilder request, String token, String body) throws Exception {
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    protected ResultActions send(MockHttpServletRequestBuilder request, String token) throws Exception {
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return mockMvc.perform(request);
    }

    protected void register(String phone) throws Exception {
        json(post("/api/auth/register"), null, """
                {"fullName":"Ana Torres","phone":"%s","password":"%s","termsAccepted":true}"""
                .formatted(phone, PASSWORD)).andExpect(status().isCreated());
    }

    protected String lastCodeSentTo(String phone) {
        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(sender, atLeastOnce()).send(eq(phone), code.capture());
        return code.getValue();
    }

    /** El nodo {@code data} de una respuesta. */
    protected JsonNode dataOf(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).get("data");
    }

    /** El par de tokens de un inicio de sesión. */
    protected JsonNode login(String phone) throws Exception {
        return dataOf(json(post("/api/auth/login"), null, """
                {"phone":"%s","password":"%s"}""".formatted(phone, PASSWORD)).andExpect(status().isOk()));
    }

    /** Registra y verifica el teléfono; devuelve el teléfono. */
    protected String verifiedAccount() throws Exception {
        String phone = newPhone();
        register(phone);
        json(post("/api/auth/verify-phone"), null, """
                {"phone":"%s","code":"%s"}""".formatted(phone, lastCodeSentTo(phone))).andExpect(status().isOk());
        return phone;
    }

    /** Cuenta verificada con el rol EMPLOYER vigente, como la deja la aprobación de la verificación de empresa. */
    protected String employerAccount() throws Exception {
        String phone = verifiedAccount();
        jdbc.update("insert into account_roles (account_id, role) select id, 'EMPLOYER' from user_accounts where phone = ?",
                phone);
        return phone;
    }

    protected String tokenOf(String phone) throws Exception {
        return login(phone).get("accessToken").asString();
    }

    protected String adminToken() throws Exception {
        String phone = verifiedAccount();
        jdbc.update("insert into account_roles (account_id, role) select id, 'ADMIN' from user_accounts where phone = ?",
                phone);
        return tokenOf(phone);
    }

    /** Una cuenta verificada con el rol MODERATOR, sin ADMIN. */
    protected String moderatorToken() throws Exception {
        String phone = verifiedAccount();
        jdbc.update("insert into account_roles (account_id, role) select id, 'MODERATOR' from user_accounts where phone = ?",
                phone);
        return tokenOf(phone);
    }

    // ---- aserciones del sobre -----------------------------------------------------------------------------

    /** Un éxito: estado de cabecera, JSON UTF-8 y los seis campos del sobre con {@code code} OK. */
    protected ResultActions expectOk(ResultActions result, int status, String path) throws Exception {
        return expectEnvelope(result, status, "OK", path).andExpect(jsonPath("$.msg").isNotEmpty());
    }

    /** Un error: el mismo sobre con {@code data} nulo y el {@code code} del catálogo. */
    protected ResultActions expectError(ResultActions result, int status, String code, String path) throws Exception {
        return expectEnvelope(result, status, code, path)
                .andExpect(jsonPath("$.data").isEmpty())
                .andExpect(jsonPath("$.msg").isNotEmpty());
    }

    private ResultActions expectEnvelope(ResultActions result, int status, String code, String path) throws Exception {
        return result.andExpect(status().is(status))
                .andExpect(content().contentType("application/json;charset=UTF-8"))
                .andExpect(jsonPath("$.data").hasJsonPath())
                .andExpect(jsonPath("$.status").doesNotExist())
                .andExpect(jsonPath("$.statusCode").doesNotExist())
                .andExpect(jsonPath("$.error").doesNotExist())
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.path").value(path))
                .andExpect(jsonPath("$.timestamp").value(org.hamcrest.Matchers.matchesPattern(TIMESTAMP_PATTERN)))
                .andExpect(jsonPath("$.details").isArray());
    }
}
