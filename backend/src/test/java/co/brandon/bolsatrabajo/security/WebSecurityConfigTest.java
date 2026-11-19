package co.brandon.bolsatrabajo.security;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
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
import java.util.Set;
import co.brandon.bolsatrabajo.auth.domain.AccountRole;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import java.util.List;

import co.brandon.bolsatrabajo.common.error.ApiErrorFactory;
import co.brandon.bolsatrabajo.publicapi.PublicHealthController;

@WebMvcTest(PublicHealthController.class)
@Import({WebSecurityConfig.class, JwtAuthFilter.class, SecurityErrorWriter.class, ApiErrorFactory.class,
        JwtService.class, PrivilegedSessionProperties.class, ClockConfig.class, LocalRsaKeyConfig.class})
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
        accountHasRoles();
    }

    /** En las rutas administrativas los roles salen de la cuenta con sus roles cargados, no del token. */
    private void accountHasRoles(AccountRole... roles) {
        UserAccount account = org.mockito.Mockito.mock(UserAccount.class);
        when(account.getStatus()).thenReturn(AccountStatus.ACTIVE);
        when(account.getRoles()).thenReturn(Set.of(roles));
        when(accounts.findWithRolesById(123L)).thenReturn(Optional.of(account));
    }

    private String token(String... claimedRoles) {
        return "Bearer " + jwtService.createAccessToken("123", List.of(claimedRoles));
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
    void adminRoleOnTheAccountPassesTheAdminRouteRoleCheck() throws Exception {
        accountHasRoles(AccountRole.ADMIN);

        mockMvc.perform(get("/api/admin/moderation").header("Authorization", token("ADMIN")))
                .andExpect(status().isNotFound());
    }

    @Test
    void roleRemovedFromTheAccountIsForbiddenEvenWithAnAdminClaimInTheToken() throws Exception {
        accountHasRoles(AccountRole.USER);

        mockMvc.perform(get("/api/admin/moderation").header("Authorization", token("ADMIN")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))
                .andExpect(jsonPath("$.data").isEmpty())
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(jsonPath("$.status").doesNotExist());
    }

    @Test
    void roleGrantedAfterTheTokenWasIssuedIsHonoredOnAdminRoutes() throws Exception {
        accountHasRoles(AccountRole.MODERATOR);

        mockMvc.perform(get("/api/admin/moderation").header("Authorization", token("USER")))
                .andExpect(status().isNotFound());
    }

    @Test
    void accountWithoutAnAdministrativeRoleIsForbiddenOnAdminRoutes() throws Exception {
        accountHasRoles();

        mockMvc.perform(get("/api/admin/moderation").header("Authorization", token()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void adminRoutesWithoutAValidSessionAre401Unauthenticated() throws Exception {
        UserAccount suspended = org.mockito.Mockito.mock(UserAccount.class);
        when(suspended.getStatus()).thenReturn(AccountStatus.SUSPENDED);
        when(suspended.getRoles()).thenReturn(Set.of(AccountRole.ADMIN));
        when(accounts.findWithRolesById(123L)).thenReturn(Optional.of(suspended));

        for (String authorization : new String[] {null, "Bearer vencido-o-invalido", token("ADMIN")}) {
            var request = get("/api/admin/moderation");
            if (authorization != null) {
                request.header("Authorization", authorization);
            }
            mockMvc.perform(request)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                    .andExpect(jsonPath("$.data").isEmpty())
                    .andExpect(jsonPath("$.path").value("/api/admin/moderation"));
        }
    }

    @Test
    void nonAdminRoutesKeepReadingTheRolesFromTheTokenWithoutLoadingThem() throws Exception {
        mockMvc.perform(get("/api/me").header("Authorization", token("USER")))
                .andExpect(status().isNotFound());

        verify(accounts).findById(123L);
        verify(accounts, never()).findWithRolesById(anyLong());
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
