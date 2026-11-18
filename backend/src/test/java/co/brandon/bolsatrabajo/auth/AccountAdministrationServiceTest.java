package co.brandon.bolsatrabajo.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import co.brandon.bolsatrabajo.auth.application.AccountAdministrationService;
import co.brandon.bolsatrabajo.auth.domain.AccountRole;
import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.dto.AccountManagementResponse;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;

@ExtendWith(MockitoExtension.class)
class AccountAdministrationServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-14T12:00:00Z");
    @Mock private UserAccountRepository accounts;

    @Test
    void listsEveryAccountWithStatusRolesAndSuspensionDetails() {
        UserAccount active = account(1L, "Ana Torres", "+573001234567");
        active.verifyPhone(NOW);
        active.grantRole(AccountRole.EMPLOYER, NOW);
        UserAccount suspended = account(2L, "Luis Rojas", "+573007654321");
        suspended.verifyPhone(NOW);
        Instant until = NOW.plusSeconds(7 * 24 * 3600);
        suspended.suspend(NOW, until, "Reportes acumulados");
        UserAccount pending = account(3L, "Eva Ruiz", "+573009998877");
        Pageable pageable = PageRequest.of(0, 20);
        when(accounts.findAll(pageable)).thenReturn(new PageImpl<>(List.of(active, suspended, pending), pageable, 3));

        Page<AccountManagementResponse> page = new AccountAdministrationService(accounts).all(pageable);
        List<AccountManagementResponse> result = page.getContent();

        assertThat(page.getTotalElements()).isEqualTo(3);

        assertThat(result).extracting(AccountManagementResponse::id).containsExactly(1L, 2L, 3L);
        assertThat(result.get(0).status()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(result.get(0).roles()).containsExactly("EMPLOYER", "USER");
        assertThat(result.get(1).status()).isEqualTo(AccountStatus.SUSPENDED);
        assertThat(result.get(1).suspendedUntil()).isEqualTo(until);
        assertThat(result.get(1).suspensionReason()).isEqualTo("Reportes acumulados");
        assertThat(result.get(2).status()).isEqualTo(AccountStatus.PENDING_VERIFICATION);
        assertThat(result.get(2).phoneVerified()).isFalse();
    }

    @Test
    void managementResponseNeverCarriesCredentials() {
        assertThat(AccountManagementResponse.class.getRecordComponents())
                .extracting(component -> component.getName().toLowerCase())
                .noneMatch(name -> name.contains("password") || name.contains("hash"));
    }

    private static UserAccount account(long id, String name, String phone) {
        UserAccount account = new UserAccount(name, phone, "bcrypt-hash", NOW, true);
        ReflectionTestUtils.setField(account, "id", id);
        return account;
    }
}
