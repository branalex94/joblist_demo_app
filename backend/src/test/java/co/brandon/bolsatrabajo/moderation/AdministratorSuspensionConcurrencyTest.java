package co.brandon.bolsatrabajo.moderation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import co.brandon.bolsatrabajo.common.error.ApiException;
import co.brandon.bolsatrabajo.common.error.ErrorCode;

import co.brandon.bolsatrabajo.PostgresIntegrationTest;
import co.brandon.bolsatrabajo.auth.domain.AccountRole;
import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.moderation.application.ModerationService;

/**
 * Dos administradores, únicos activos, se suspenden mutuamente al mismo tiempo desde dos hilos y dos
 * transacciones reales. Sin el bloqueo de los administradores activos ambas suspensiones se aplicarían y la
 * plataforma quedaría sin acceso administrativo. Los datos se confirman entre hilos, así que la prueba los
 * borra al terminar.
 */
class AdministratorSuspensionConcurrencyTest extends PostgresIntegrationTest {
    private static final Instant NOW = Instant.parse("2026-11-14T12:00:00Z");
    private static final int ROUNDS = 20;

    @Autowired private ModerationService moderation;
    @Autowired private UserAccountRepository accounts;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void mutualSuspensionsOfTheOnlyActiveAdministratorsLeaveExactlyOneActive() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        List<Long> created = new ArrayList<>();
        try {
            for (int round = 0; round < ROUNDS; round++) {
                UserAccount first = admin("+57311000" + String.format("%04d", round * 2));
                UserAccount second = admin("+57311000" + String.format("%04d", round * 2 + 1));
                created.add(first.getId());
                created.add(second.getId());

                CountDownLatch start = new CountDownLatch(1);
                Future<Boolean> firstSuspendsSecond = executor.submit(suspend(start, first, second));
                Future<Boolean> secondSuspendsFirst = executor.submit(suspend(start, second, first));
                start.countDown();

                int applied = (firstSuspendsSecond.get() ? 1 : 0) + (secondSuspendsFirst.get() ? 1 : 0);
                long stillActive = accounts.findAllById(List.of(first.getId(), second.getId())).stream()
                        .filter(account -> account.getStatus() == AccountStatus.ACTIVE).count();

                assertThat(applied).as("suspensiones aplicadas en la ronda %d", round).isEqualTo(1);
                assertThat(stillActive).as("administradores activos tras la ronda %d", round).isEqualTo(1);

                cleanUp(List.of(first.getId(), second.getId()));
            }
        } finally {
            executor.shutdownNow();
            cleanUp(created);
        }
    }

    private Callable<Boolean> suspend(CountDownLatch start, UserAccount actor, UserAccount target) {
        return () -> {
            start.await();
            try {
                moderation.suspendAccount(String.valueOf(actor.getId()), target.getId(), null, "Prueba de concurrencia");
                return true;
            } catch (ApiException conflict) {
                assertThat(conflict.errorCode()).isEqualTo(ErrorCode.LAST_ACTIVE_ADMIN);
                return false;
            }
        };
    }

    private UserAccount admin(String phone) {
        UserAccount account = new UserAccount("Admin " + phone, phone, "!test-hash", NOW);
        account.verifyPhone(NOW);
        account.grantRole(AccountRole.ADMIN, NOW);
        return accounts.saveAndFlush(account);
    }

    private void cleanUp(List<Long> ids) {
        for (Long id : ids) {
            jdbc.update("delete from moderation_notices where recipient_id = ?", id);
            jdbc.update("delete from moderation_actions where target_type = 'USER' and target_id = ?", String.valueOf(id));
            jdbc.update("delete from refresh_tokens where subject = ?", String.valueOf(id));
            jdbc.update("delete from account_roles where account_id = ?", id);
            jdbc.update("delete from user_accounts where id = ?", id);
        }
    }
}
