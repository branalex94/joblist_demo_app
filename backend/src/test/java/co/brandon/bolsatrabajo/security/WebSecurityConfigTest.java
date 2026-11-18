package co.brandon.bolsatrabajo.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import java.util.Optional;
import static org.mockito.Mockito.when;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import java.util.List;

import co.brandon.bolsatrabajo.common.error.ApiErrorFactory;
import co.brandon.bolsatrabajo.publicapi.PublicHealthController;

@WebMvcTest(PublicHealthController.class)
@Import({WebSecurityConfig.class, JwtAuthFilter.class, SecurityErrorWriter.class, ApiErrorFactory.class,
        JwtService.class, ClockConfig.class, LocalRsaKeyConfig.class})
@ActiveProfiles("local")
class WebSecurityConfigTest {
    @MockitoBean private UserAccountRepository accounts;
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @org.junit.jupiter.api.BeforeEach
    void activeAccountForSignedRequests() {
        UserAccount account = org.mockito.Mockito.mock(UserAccount.class);
        when(account.getStatus()).thenReturn(AccountStatus.ACTIVE);
        when(accounts.findById(123L)).thenReturn(Optional.of(account));
    }

    @Test
    void apiRequiresAuthenticationByDefaultAndReturnsJson401() throws Exception {
        mockMvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentType("application/json;charset=UTF-8"))
                .andExpect(jsonPath("$.status").doesNotExist())
                .andExpect(jsonPath("$.error").doesNotExist())
                .andExpect(jsonPath("$.data").isEmpty())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.msg").isNotEmpty())
                .andExpect(jsonPath("$.path").value("/api/me"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.details").isArray())
                .andExpect(jsonPath("$.details").isEmpty());
    }

    @Test
    void adminRoutesRejectAuthenticatedUsersWithoutAdminRole() throws Exception {
        mockMvc.perform(get("/api/admin/moderation")
                        .header("Authorization", "Bearer " + jwtService.createAccessToken("123")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mockMvc.perform(get("/api/admin/categories")
                        .header("Authorization", "Bearer " + jwtService.createAccessToken("123", List.of("USER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminRoleClaimPassesTheAdminRouteRoleCheck() throws Exception {
        mockMvc.perform(get("/api/admin/moderation")
                        .header("Authorization", "Bearer " + jwtService.createAccessToken("123", List.of("ADMIN"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void suspendedAccessTokenIsRejectedButCanReachAppealSubmission() throws Exception {
        UserAccount account = org.mockito.Mockito.mock(UserAccount.class);
        when(account.getStatus()).thenReturn(AccountStatus.SUSPENDED);
        when(accounts.findById(123L)).thenReturn(Optional.of(account));
        String token = jwtService.createAccessToken("123", List.of("USER"));

        mockMvc.perform(get("/api/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/appeals").header("Authorization", "Bearer " + token)
                        .contentType("application/json").content("{}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void publicHealthRouteDoesNotRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/public/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.data.status").value("ok"))
                .andExpect(jsonPath("$.tokenHash").doesNotExist())
                .andExpect(jsonPath("$.subject").doesNotExist());
    }

    @Test
    void activeCategoryListIsPublic() throws Exception {
        mockMvc.perform(get("/api/categories"))
                .andExpect(status().isNotFound());
    }

    @Test
    void privateOfferAndApplicationEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/offers/90/applications"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(get("/api/applications/mine"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(get("/api/offers/mine"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void corsRejectsOriginOutsideAllowList() throws Exception {
        mockMvc.perform(options("/api/public/health")
                        .header("Origin", "http://localhost:9999")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }
}
