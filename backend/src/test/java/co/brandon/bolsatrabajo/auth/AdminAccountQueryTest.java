package co.brandon.bolsatrabajo.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import co.brandon.bolsatrabajo.PostgresIntegrationTest;
import co.brandon.bolsatrabajo.auth.domain.AccountRole;
import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;

/** Consulta de administradores activos con bloqueo, contra PostgreSQL real. Cada prueba revierte sus datos. */
@Transactional
class AdminAccountQueryTest extends PostgresIntegrationTest {
    private static final Instant NOW = Instant.parse("2026-11-14T12:00:00Z");

    @Autowired private UserAccountRepository accounts;

    @Test
    void returnsOnlyActiveAdministratorsOrderedById() {
        UserAccount first = account("+573100000001", AccountRole.ADMIN);
        UserAccount second = account("+573100000002", AccountRole.ADMIN);
        account("+573100000003", AccountRole.MODERATOR);
        account("+573100000004", AccountRole.EMPLOYER);

        List<UserAccount> admins = accounts.findAllByRoleAndStatusForUpdate(AccountRole.ADMIN, AccountStatus.ACTIVE);

        assertThat(admins).extracting(UserAccount::getId).containsExactly(first.getId(), second.getId());
    }

    @Test
    void excludesSuspendedAdministrators() {
        UserAccount active = account("+573100000011", AccountRole.ADMIN);
        UserAccount suspended = account("+573100000012", AccountRole.ADMIN);
        suspended.suspend(NOW, null, "Prueba");
        accounts.saveAndFlush(suspended);

        List<UserAccount> admins = accounts.findAllByRoleAndStatusForUpdate(AccountRole.ADMIN, AccountStatus.ACTIVE);

        assertThat(admins).extracting(UserAccount::getId).contains(active.getId()).doesNotContain(suspended.getId());
    }

    @Test
    void doesNotDuplicateAnAccountThatHasSeveralRoles() {
        UserAccount multi = account("+573100000021", AccountRole.ADMIN);
        multi.grantRole(AccountRole.MODERATOR, NOW);
        multi.grantRole(AccountRole.EMPLOYER, NOW);
        accounts.saveAndFlush(multi);

        List<UserAccount> admins = accounts.findAllByRoleAndStatusForUpdate(AccountRole.ADMIN, AccountStatus.ACTIVE);

        assertThat(admins).filteredOn(a -> a.getId().equals(multi.getId())).hasSize(1);
    }

    private UserAccount account(String phone, AccountRole role) {
        UserAccount account = new UserAccount("Cuenta " + phone, phone, "!test-hash", NOW);
        account.verifyPhone(NOW);
        account.grantRole(role, NOW);
        return accounts.saveAndFlush(account);
    }
}
