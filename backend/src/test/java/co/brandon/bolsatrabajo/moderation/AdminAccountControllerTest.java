package co.brandon.bolsatrabajo.moderation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import co.brandon.bolsatrabajo.moderation.api.AdminAccountController;
import co.brandon.bolsatrabajo.moderation.application.AccountAdministrationService;
import co.brandon.bolsatrabajo.auth.domain.AccountRole;
import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.dto.AccountManagementResponse;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.common.error.ApiErrorFactory;
import co.brandon.bolsatrabajo.security.ClockConfig;
import co.brandon.bolsatrabajo.security.JwtAuthFilter;
import co.brandon.bolsatrabajo.security.JwtService;
import co.brandon.bolsatrabajo.security.LocalRsaKeyConfig;
import co.brandon.bolsatrabajo.security.PrivilegedSessionProperties;
import co.brandon.bolsatrabajo.security.SecurityErrorWriter;
import co.brandon.bolsatrabajo.security.WebSecurityConfig;

@WebMvcTest(AdminAccountController.class)
@Import({WebSecurityConfig.class, JwtAuthFilter.class, SecurityErrorWriter.class, ApiErrorFactory.class,
        JwtService.class, PrivilegedSessionProperties.class, ClockConfig.class, LocalRsaKeyConfig.class})
@ActiveProfiles("local")
class AdminAccountControllerTest {
    @MockitoBean private UserAccountRepository accounts;
    @MockitoBean private AccountAdministrationService administration;
    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;

    /** La cuenta 123 está activa y tiene exactamente estos roles; el token solo identifica a la persona. */
    private void accountHasRoles(AccountRole... roles) {
        UserAccount account = org.mockito.Mockito.mock(UserAccount.class);
        when(account.getStatus()).thenReturn(AccountStatus.ACTIVE);
        when(account.getRoles()).thenReturn(Set.of(roles));
        when(accounts.findWithRolesById(123L)).thenReturn(Optional.of(account));
    }

    @Test
    void anonymousRequestIsRejected() throws Exception {
        mockMvc.perform(get("/api/admin/accounts")).andExpect(status().isUnauthorized());
        verifyNoInteractions(administration);
    }

    @Test
    void regularUserAndEmployerCannotListAccounts() throws Exception {
        for (String role : List.of("USER", "EMPLOYER")) {
            mockMvc.perform(get("/api/admin/accounts").header("Authorization", bearer(role)))
                    .andExpect(status().isForbidden());
        }
        verifyNoInteractions(administration);
    }

    @Test
    void moderatorAndAdminCanListAccounts() throws Exception {
        when(administration.all(any(Pageable.class))).thenAnswer(call -> new PageImpl<>(
                List.of(new AccountManagementResponse(7L, "Ana Torres", "+573001234567", true, AccountStatus.ACTIVE,
                        List.of("USER"), null, null, 2L)), call.<Pageable>getArgument(0), 1));
        for (String role : List.of("MODERATOR", "ADMIN")) {
            mockMvc.perform(get("/api/admin/accounts").header("Authorization", bearer(role)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("OK"))
                    .andExpect(jsonPath("$.data.content[0].id").value(7))
                    .andExpect(jsonPath("$.data.content[0].status").value("ACTIVE"))
                    .andExpect(jsonPath("$.data.content[0].roles[0]").value("USER"))
                    .andExpect(jsonPath("$.data.content[0].warningCount").value(2))
                    .andExpect(jsonPath("$.data.page.totalElements").value(1))
                    .andExpect(jsonPath("$.data.page.size").value(20));
        }
    }

    @Test
    void tokenClaimingAdminWithoutTheRoleOnTheAccountIsForbidden() throws Exception {
        accountHasRoles(AccountRole.USER);
        String token = "Bearer " + jwtService.createAccessToken("123", List.of("ADMIN"));

        mockMvc.perform(get("/api/admin/accounts").header("Authorization", token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))
                .andExpect(jsonPath("$.data").isEmpty());
        verifyNoInteractions(administration);
    }

    /** Autoriza la cuenta 123 con el rol dado y devuelve un token cuyo contenido de roles no importa. */
    private String bearer(String role) {
        accountHasRoles(AccountRole.valueOf(role));
        return "Bearer " + jwtService.createAccessToken("123", List.of(role));
    }
}
