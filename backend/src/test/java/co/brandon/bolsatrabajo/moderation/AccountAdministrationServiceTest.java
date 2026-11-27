package co.brandon.bolsatrabajo.moderation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import co.brandon.bolsatrabajo.auth.domain.AccountRole;
import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.dto.AccountManagementResponse;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.moderation.application.AccountAdministrationService;
import co.brandon.bolsatrabajo.moderation.persistence.ModerationActionRepository;
import co.brandon.bolsatrabajo.moderation.persistence.ModerationActionRepository.ActionCount;

@ExtendWith(MockitoExtension.class)
class AccountAdministrationServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-14T12:00:00Z");
    @Mock private UserAccountRepository accounts;
    @Mock private ModerationActionRepository actions;

    private AccountAdministrationService service() {
        return new AccountAdministrationService(accounts, actions);
    }

    private static ActionCount count(long targetId, long total) {
        return new ActionCount() {
            @Override public String getTargetId() { return String.valueOf(targetId); }
            @Override public long getTotal() { return total; }
        };
    }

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
        when(actions.countByTargetIds(any(), any(), any())).thenReturn(List.of());

        Page<AccountManagementResponse> page = service().all(pageable);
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
    void eachAccountOfThePageCarriesItsOwnWarningCountAndTheOthersAreZero() {
        UserAccount first = account(1L, "Ana Torres", "+573001234567");
        UserAccount second = account(2L, "Luis Rojas", "+573007654321");
        UserAccount third = account(3L, "Eva Ruiz", "+573009998877");
        Pageable pageable = PageRequest.of(0, 20);
        when(accounts.findAll(pageable)).thenReturn(new PageImpl<>(List.of(first, second, third), pageable, 3));
        when(actions.countByTargetIds(any(), any(), any())).thenReturn(List.of(count(1L, 3), count(3L, 1)));

        List<AccountManagementResponse> result = service().all(pageable).getContent();

        assertThat(result).extracting(AccountManagementResponse::warningCount).containsExactly(3L, 0L, 1L);
    }

    @Test
    void theWarningsOfAWholePageAreCountedWithASingleGroupedQuery() {
        Pageable pageable = PageRequest.of(0, 20);
        when(accounts.findAll(pageable)).thenReturn(new PageImpl<>(
                List.of(account(1L, "Ana", "+573001234567"), account(2L, "Luis", "+573007654321")), pageable, 2));
        when(actions.countByTargetIds(any(), any(), any())).thenReturn(List.of());

        service().all(pageable);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<String>> ids = ArgumentCaptor.forClass(Collection.class);
        verify(actions).countByTargetIds(org.mockito.ArgumentMatchers.eq("USER"), org.mockito.ArgumentMatchers.eq("WARN"), ids.capture());
        assertThat(ids.getValue()).containsExactlyInAnyOrder("1", "2");
        verify(actions, never()).countByTargetTypeAndTargetIdAndAction(any(), any(), any());
    }

    @Test
    void anEmptyPageDoesNotAskForCounts() {
        Pageable pageable = PageRequest.of(5, 20);
        when(accounts.findAll(pageable)).thenReturn(new PageImpl<>(List.of(), pageable, 0));

        assertThat(service().all(pageable).getContent()).isEmpty();

        verifyNoInteractions(actions);
    }

    @Test
    void aSingleAccountCountsItsOwnWarnings() {
        UserAccount account = account(7L, "Ana Torres", "+573001234567");
        when(actions.countByTargetTypeAndTargetIdAndAction("USER", "7", "WARN")).thenReturn(2L);

        AccountManagementResponse response = service().response(account);

        assertThat(response.id()).isEqualTo(7L);
        assertThat(response.warningCount()).isEqualTo(2L);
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
