package co.brandon.bolsatrabajo.common.web;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.common.error.ApiErrorController;
import co.brandon.bolsatrabajo.common.error.ApiErrorFactory;
import co.brandon.bolsatrabajo.common.error.ApiException;
import co.brandon.bolsatrabajo.common.error.ErrorCode;
import co.brandon.bolsatrabajo.common.error.GlobalExceptionHandler;
import co.brandon.bolsatrabajo.security.ClockConfig;
import co.brandon.bolsatrabajo.security.JwtAuthFilter;
import co.brandon.bolsatrabajo.security.JwtService;
import co.brandon.bolsatrabajo.security.LocalRsaKeyConfig;
import co.brandon.bolsatrabajo.security.PrivilegedSessionProperties;
import co.brandon.bolsatrabajo.security.SecurityErrorWriter;
import co.brandon.bolsatrabajo.security.WebSecurityConfig;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

/**
 * Forma de cada tipo de respuesta del contrato, con un controlador de prueba: recurso, colección, creación,
 * acción de estado, acción sin resultado y error (de negocio, de validación, 401 y 403). Verifica el estado de la
 * cabecera, el tipo de contenido y los seis campos del sobre en cada caso.
 */
@WebMvcTest(ApiResponseShapeContractTest.ProbeController.class)
@Import({ApiResponseShapeContractTest.ProbeController.class, WebSecurityConfig.class, JwtAuthFilter.class,
        SecurityErrorWriter.class, ApiErrorFactory.class, ApiErrorController.class, GlobalExceptionHandler.class,
        ApiResponseContextAdvice.class, JwtService.class, PrivilegedSessionProperties.class, ClockConfig.class, LocalRsaKeyConfig.class})
@ActiveProfiles("local")
class ApiResponseShapeContractTest {
    private static final String TIMESTAMP = "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d{3})?Z";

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

    private String bearer(String role) {
        return "Bearer " + jwtService.createAccessToken("7", List.of(role));
    }

    /** El sobre completo: estado de cabecera, JSON UTF-8, seis campos y ninguno de los que viven en la cabecera. */
    private ResultActions envelope(ResultActions result, int status, String code, String path) throws Exception {
        return result.andExpect(status().is(status))
                .andExpect(content().contentType("application/json;charset=UTF-8"))
                .andExpect(jsonPath("$.length()").value(6))
                .andExpect(jsonPath("$.data").hasJsonPath())
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.msg").isNotEmpty())
                .andExpect(jsonPath("$.details").isArray())
                .andExpect(jsonPath("$.timestamp").value(org.hamcrest.Matchers.matchesPattern(TIMESTAMP)))
                .andExpect(jsonPath("$.path").value(path))
                .andExpect(jsonPath("$.status").doesNotExist())
                .andExpect(jsonPath("$.statusCode").doesNotExist())
                .andExpect(jsonPath("$.error").doesNotExist());
    }

    @Test
    void aResourceIs200WithTheObjectInData() throws Exception {
        envelope(mockMvc.perform(get("/api/probe/resource").header("Authorization", bearer("USER"))), 200, "OK",
                "/api/probe/resource")
                .andExpect(jsonPath("$.data.id").value(7))
                .andExpect(jsonPath("$.details").isEmpty());
    }

    @Test
    void aCollectionIs200WithAPageInData() throws Exception {
        envelope(mockMvc.perform(get("/api/probe/collection").header("Authorization", bearer("USER"))), 200, "OK",
                "/api/probe/collection")
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data.content.length()").value(2))
                .andExpect(jsonPath("$.data.page.size").value(2))
                .andExpect(jsonPath("$.data.page.number").value(0))
                .andExpect(jsonPath("$.data.page.totalElements").value(5))
                .andExpect(jsonPath("$.data.page.totalPages").value(3));
    }

    @Test
    void aCreationIs201WithTheCreatedObject() throws Exception {
        envelope(mockMvc.perform(post("/api/probe/resource").header("Authorization", bearer("USER"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"nuevo\"}")), 201, "OK",
                "/api/probe/resource")
                .andExpect(jsonPath("$.data.name").value("nuevo"));
    }

    @Test
    void aStateActionIs200WithTheUpdatedObject() throws Exception {
        envelope(mockMvc.perform(patch("/api/probe/resource/7/close").header("Authorization", bearer("USER"))),
                200, "OK", "/api/probe/resource/7/close")
                .andExpect(jsonPath("$.data.id").value(7))
                .andExpect(jsonPath("$.data.closed").value(true));
    }

    @Test
    void anActionWithoutAResultIs200WithNullData() throws Exception {
        envelope(mockMvc.perform(post("/api/probe/ping").header("Authorization", bearer("USER"))), 200, "OK",
                "/api/probe/ping")
                .andExpect(jsonPath("$.data").value((Object) null));
    }

    @Test
    void aBusinessErrorKeepsTheEnvelopeWithTheCatalogCode() throws Exception {
        envelope(mockMvc.perform(get("/api/probe/conflict").header("Authorization", bearer("USER"))), 409,
                "PHONE_ALREADY_REGISTERED", "/api/probe/conflict")
                .andExpect(jsonPath("$.data").value((Object) null))
                .andExpect(jsonPath("$.details").isEmpty());
    }

    @Test
    void aValidationErrorListsFieldDetailsInTheSameEnvelope() throws Exception {
        envelope(mockMvc.perform(post("/api/probe/resource").header("Authorization", bearer("USER"))
                .contentType(MediaType.APPLICATION_JSON).content("{}")), 400, "VALIDATION_FAILED",
                "/api/probe/resource")
                .andExpect(jsonPath("$.data").value((Object) null))
                .andExpect(jsonPath("$.details[0].field").value("name"))
                .andExpect(jsonPath("$.details[0].code").value("NOT_BLANK"))
                .andExpect(jsonPath("$.details[0].msg").isNotEmpty());
    }

    @Test
    void noSessionIs401InTheSameEnvelope() throws Exception {
        envelope(mockMvc.perform(get("/api/probe/resource")), 401, "UNAUTHENTICATED", "/api/probe/resource")
                .andExpect(jsonPath("$.data").value((Object) null));
    }

    @Test
    void aMissingRoleIs403InTheSameEnvelope() throws Exception {
        envelope(mockMvc.perform(get("/api/admin/probe").header("Authorization", bearer("USER"))), 403,
                "ACCESS_DENIED", "/api/admin/probe")
                .andExpect(jsonPath("$.data").value((Object) null));
    }

    @RestController
    @RequestMapping("/api")
    static class ProbeController {
        record Body(@NotBlank String name) {}

        record Resource(long id, String name, boolean closed) {}

        @GetMapping("/probe/resource")
        ApiResponse<Resource> resource() {
            return ApiResponse.ok(new Resource(7, "uno", false));
        }

        @GetMapping("/probe/collection")
        ApiResponse<PageResponse<Resource>> collection() {
            return ApiResponse.ok(PageResponse.of(new PageImpl<>(
                    List.of(new Resource(1, "uno", false), new Resource(2, "dos", false)), PageRequest.of(0, 2), 5)));
        }

        @PostMapping("/probe/resource")
        @ResponseStatus(HttpStatus.CREATED)
        ApiResponse<Resource> create(@Valid @RequestBody Body body) {
            return ApiResponse.created(new Resource(8, body.name(), false));
        }

        @PatchMapping("/probe/resource/{id}/close")
        ApiResponse<Resource> close(@org.springframework.web.bind.annotation.PathVariable long id) {
            return ApiResponse.ok(new Resource(id, "uno", true));
        }

        @PostMapping("/probe/ping")
        ApiResponse<Void> ping() {
            return ApiResponse.empty();
        }

        @GetMapping("/probe/conflict")
        ApiResponse<Void> conflict() {
            throw new ApiException(ErrorCode.PHONE_ALREADY_REGISTERED);
        }
    }
}
