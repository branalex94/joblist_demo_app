package co.brandon.bolsatrabajo.common.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.security.ClockConfig;
import co.brandon.bolsatrabajo.security.JwtAuthFilter;
import co.brandon.bolsatrabajo.security.JwtService;
import co.brandon.bolsatrabajo.security.LocalRsaKeyConfig;
import co.brandon.bolsatrabajo.security.PrivilegedSessionProperties;
import co.brandon.bolsatrabajo.security.SecurityErrorWriter;
import co.brandon.bolsatrabajo.security.WebSecurityConfig;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Contrato de errores: cada familia de fallo produce el mismo cuerpo, con su estado y su code estable. */
@WebMvcTest(ErrorContractTest.ProbeController.class)
@Import({ErrorContractTest.ProbeController.class, WebSecurityConfig.class, JwtAuthFilter.class,
        SecurityErrorWriter.class, ApiErrorFactory.class, ApiErrorController.class, GlobalExceptionHandler.class,
        JwtService.class, PrivilegedSessionProperties.class, ClockConfig.class, LocalRsaKeyConfig.class})
@ActiveProfiles("local")
@ExtendWith(OutputCaptureExtension.class)
class ErrorContractTest {
    static final String SECRET = "jdbc:postgresql://db.internal/secret password=hunter2";

    @MockitoBean private UserAccountRepository accounts;
    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;

    @BeforeEach
    void activeAccount() {
        UserAccount account = Mockito.mock(UserAccount.class);
        when(account.getStatus()).thenReturn(AccountStatus.ACTIVE);
        when(accounts.findById(7L)).thenReturn(Optional.of(account));
        // Las rutas /api/admin/** leen los roles de la cuenta (sin roles aquí), no del token.
        when(accounts.findWithRolesById(7L)).thenReturn(Optional.of(account));
    }

    private String bearer() {
        return "Bearer " + jwtService.createAccessToken("7", List.of("USER"));
    }

    private org.springframework.test.web.servlet.ResultActions expectBody(
            org.springframework.test.web.servlet.ResultActions result, int status, String code,
            String path) throws Exception {
        return result.andExpect(status().is(status))
                .andExpect(content().contentType("application/json;charset=UTF-8"))
                .andExpect(jsonPath("$.status").doesNotExist())
                .andExpect(jsonPath("$.statusCode").doesNotExist())
                .andExpect(jsonPath("$.error").doesNotExist())
                .andExpect(jsonPath("$.data").hasJsonPath())
                .andExpect(jsonPath("$.data").isEmpty())
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.msg").isNotEmpty())
                .andExpect(jsonPath("$.path").value(path))
                .andExpect(jsonPath("$.timestamp").value(org.hamcrest.Matchers.matchesPattern(
                        "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d{3})?Z")))
                .andExpect(jsonPath("$.details").isArray());
    }

    @Test
    void validationFailureListsEachInvalidField() throws Exception {
        expectBody(mockMvc.perform(post("/api/probe/validated").header("Authorization", bearer())
                .contentType(MediaType.APPLICATION_JSON).content("{}")),
                400, "VALIDATION_FAILED", "/api/probe/validated")
                .andExpect(jsonPath("$.details.length()").value(2))
                .andExpect(jsonPath("$.details[?(@.field=='name')].code").value("NOT_BLANK"))
                .andExpect(jsonPath("$.details[?(@.field=='name')].msg").value("No debe estar vacío."))
                .andExpect(jsonPath("$.details[?(@.field=='code')].code").value("NOT_BLANK"))
                .andExpect(jsonPath("$.details[0].msg").isNotEmpty());
    }

    @Test
    void malformedJsonIs400() throws Exception {
        expectBody(mockMvc.perform(post("/api/probe/validated").header("Authorization", bearer())
                .contentType(MediaType.APPLICATION_JSON).content("{not json")),
                400, "MALFORMED_REQUEST", "/api/probe/validated")
                .andExpect(jsonPath("$.details").isEmpty());
    }

    @Test
    void invalidPathVariableTypeIs400() throws Exception {
        expectBody(mockMvc.perform(get("/api/probe/items/abc").header("Authorization", bearer())),
                400, "INVALID_PARAMETER", "/api/probe/items/abc")
                .andExpect(jsonPath("$.details[0].field").value("id"));
    }

    @Test
    void missingRequiredParameterIs400() throws Exception {
        expectBody(mockMvc.perform(get("/api/probe/required").header("Authorization", bearer())),
                400, "INVALID_PARAMETER", "/api/probe/required")
                .andExpect(jsonPath("$.details[0].field").value("q"));
    }

    @Test
    void missingTokenIs401WithTheSameBody() throws Exception {
        expectBody(mockMvc.perform(get("/api/probe/items/1")),
                401, "UNAUTHENTICATED", "/api/probe/items/1")
                .andExpect(jsonPath("$.details").isEmpty());
    }

    @Test
    void missingRoleIs403WithTheSameBody() throws Exception {
        expectBody(mockMvc.perform(get("/api/admin/probe").header("Authorization", bearer())),
                403, "ACCESS_DENIED", "/api/admin/probe");
    }

    @Test
    void accessDeniedRaisedByAControllerIs403() throws Exception {
        expectBody(mockMvc.perform(get("/api/probe/denied").header("Authorization", bearer())),
                403, "ACCESS_DENIED", "/api/probe/denied");
    }

    @Test
    void unknownRouteIs404() throws Exception {
        expectBody(mockMvc.perform(get("/api/probe/nowhere").header("Authorization", bearer())),
                404, "RESOURCE_NOT_FOUND", "/api/probe/nowhere")
                .andExpect(jsonPath("$.details").isEmpty());
    }

    @Test
    void unsupportedMethodIs405() throws Exception {
        expectBody(mockMvc.perform(post("/api/probe/items/1").header("Authorization", bearer())),
                405, "METHOD_NOT_ALLOWED", "/api/probe/items/1");
    }

    @Test
    void unsupportedContentTypeIs415() throws Exception {
        expectBody(mockMvc.perform(post("/api/probe/validated").header("Authorization", bearer())
                .contentType(MediaType.TEXT_PLAIN).content("hola")),
                415, "UNSUPPORTED_MEDIA_TYPE", "/api/probe/validated");
    }

    @Test
    void businessConflictIs409WithItsStableCode() throws Exception {
        expectBody(mockMvc.perform(get("/api/probe/conflict").header("Authorization", bearer())),
                409, "PHONE_ALREADY_REGISTERED", "/api/probe/conflict")
                .andExpect(jsonPath("$.msg").value(ErrorCode.PHONE_ALREADY_REGISTERED.defaultMessage()))
                .andExpect(jsonPath("$.details").isEmpty());
    }

    @Test
    void unexpectedFailureIs500WithoutInternalDetails(CapturedOutput output) throws Exception {
        String body = expectBody(mockMvc.perform(get("/api/probe/boom").header("Authorization", bearer())),
                500, "INTERNAL_ERROR", "/api/probe/boom")
                .andExpect(jsonPath("$.msg").value(ErrorCode.INTERNAL_ERROR.defaultMessage()))
                .andExpect(jsonPath("$.details").isEmpty())
                .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain("hunter2", "jdbc", "IllegalStateException", "ProbeController");
        assertThat(output.getAll()).contains("Unexpected error on GET /api/probe/boom").contains("hunter2");
    }

    @RestController
    @RequestMapping("/api")
    static class ProbeController {
        record Body(@NotBlank String name, @NotBlank @Size(min = 3) String code) {}

        @PostMapping(value = "/probe/validated", consumes = MediaType.APPLICATION_JSON_VALUE)
        String validated(@Valid @RequestBody Body body) {
            return "ok";
        }

        @GetMapping("/probe/items/{id}")
        String item(@PathVariable Long id) {
            return "ok";
        }

        @GetMapping("/probe/required")
        String required(@RequestParam String q) {
            return q;
        }

        @GetMapping("/probe/denied")
        String denied() {
            throw new org.springframework.security.access.AccessDeniedException("nope");
        }

        @GetMapping("/probe/conflict")
        String conflict() {
            throw new ApiException(ErrorCode.PHONE_ALREADY_REGISTERED);
        }

        @GetMapping("/probe/boom")
        String boom() {
            throw new IllegalStateException(SECRET);
        }
    }
}
