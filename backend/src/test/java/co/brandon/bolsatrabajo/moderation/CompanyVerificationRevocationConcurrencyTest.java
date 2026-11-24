package co.brandon.bolsatrabajo.moderation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import co.brandon.bolsatrabajo.PostgresIntegrationTest;
import co.brandon.bolsatrabajo.auth.domain.AccountRole;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.common.error.ApiException;
import co.brandon.bolsatrabajo.common.error.ErrorCode;
import co.brandon.bolsatrabajo.moderation.application.CompanyVerificationRevocationService;

/**
 * La revocación de la verificación de una empresa con transacciones reales: dos moderadores que revocan a la vez
 * dejan una sola revocación (una respuesta y un conflicto) con las ofertas inactivadas y el aviso enviados una vez, y
 * una revocación que falla a mitad no deja nada cambiado. Los datos se confirman entre hilos, así que se borran al
 * terminar.
 */
class CompanyVerificationRevocationConcurrencyTest extends PostgresIntegrationTest {
    private static final Instant NOW = Instant.parse("2026-11-24T12:00:00Z");
    private static final int ROUNDS = 10;

    @Autowired private CompanyVerificationRevocationService revocation;
    @Autowired private UserAccountRepository accounts;
    @Autowired private JdbcTemplate jdbc;

    private final List<Long> accountIds = new ArrayList<>();
    private final List<Long> categoryIds = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        for (Long id : accountIds) {
            String owned = "select id from job_offers where author_id = " + id;
            jdbc.update("delete from moderation_actions where target_type = 'OFFER' and target_id in ("
                    + "select cast(id as varchar) from job_offers where author_id = " + id + ")");
            jdbc.update("delete from moderation_actions where target_type = 'USER' and target_id = ?", String.valueOf(id));
            jdbc.update("delete from moderation_notices where recipient_id = ?", id);
            jdbc.update("delete from job_applications where offer_id in (" + owned + ")");
            jdbc.update("delete from job_offers where author_id = ?", id);
            jdbc.update("delete from company_verifications where account_id = ?", id);
            jdbc.update("delete from account_roles where account_id = ?", id);
            jdbc.update("delete from user_accounts where id = ?", id);
        }
        for (Long id : categoryIds) {
            jdbc.update("delete from offer_categories where id = ?", id);
        }
        accountIds.clear();
        categoryIds.clear();
    }

    @Test
    void twoModeratorsRevokingTheSameVerificationAtOnceRevokeItOnce() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            for (int round = 0; round < ROUNDS; round++) {
                Company company = company("+57312000" + String.format("%04d", round), 2);

                CountDownLatch start = new CountDownLatch(1);
                Future<Boolean> first = executor.submit(revoke(start, company.verificationId(), "101"));
                Future<Boolean> second = executor.submit(revoke(start, company.verificationId(), "102"));
                start.countDown();

                int revoked = (first.get() ? 1 : 0) + (second.get() ? 1 : 0);

                assertThat(revoked).as("revocaciones aplicadas en la ronda %d", round).isEqualTo(1);
                assertThat(verificationStatus(company.verificationId())).isEqualTo("REVOKED");
                assertThat(count("select count(*) from moderation_notices where recipient_id = ?", company.accountId()))
                        .as("avisos en la ronda %d", round).isEqualTo(1);
                assertThat(count("select count(*) from moderation_actions where action = 'INACTIVATED' "
                        + "and target_id in (select cast(id as varchar) from job_offers where author_id = ?)",
                        company.accountId())).as("ofertas inactivadas en la ronda %d", round).isEqualTo(2);
                assertThat(count("select count(*) from job_offers where author_id = ? and status = 'INACTIVE'",
                        company.accountId())).isEqualTo(2);
            }
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void aRevocationThatFailsHalfwayLeavesEverythingAsItWas() throws Exception {
        Company company = company("+57312999000", 2);
        // Más largo que review_reason (500): la escritura falla al confirmar, con la verificación y las ofertas ya
        // modificadas en memoria, y la transacción completa debe deshacerse.
        String tooLong = "x".repeat(700);

        assertThatThrownBy(() -> revocation.revoke("101", company.verificationId(), tooLong))
                .isNotInstanceOf(ApiException.class);

        assertThat(verificationStatus(company.verificationId())).isEqualTo("VERIFIED");
        assertThat(count("select count(*) from account_roles where account_id = ? and role = 'EMPLOYER'",
                company.accountId())).isEqualTo(1);
        assertThat(count("select count(*) from job_offers where author_id = ? and status = 'ACTIVE'",
                company.accountId())).isEqualTo(2);
        assertThat(count("select count(*) from moderation_notices where recipient_id = ?", company.accountId())).isZero();
        assertThat(count("select count(*) from moderation_actions where target_type = 'USER' and target_id = ?",
                String.valueOf(company.accountId()))).isZero();
    }

    // ---- datos --------------------------------------------------------------------------------------------

    private record Company(long accountId, long verificationId) {}

    private Callable<Boolean> revoke(CountDownLatch start, long verificationId, String actor) {
        return () -> {
            start.await();
            try {
                revocation.revoke(actor, verificationId, "Prueba de concurrencia");
                return true;
            } catch (ApiException conflict) {
                assertThat(conflict.errorCode()).isEqualTo(ErrorCode.VERIFICATION_NOT_REVOCABLE);
                return false;
            }
        };
    }

    private Company company(String phone, int activeJobs) {
        UserAccount account = new UserAccount("Empresa " + phone, phone, "!test-hash", NOW);
        account.verifyPhone(NOW);
        account.grantRole(AccountRole.EMPLOYER, NOW);
        account = accounts.saveAndFlush(account);
        accountIds.add(account.getId());
        long verification = jdbc.queryForObject("""
                insert into company_verifications (account_id, submitted_at, status, tax_id, check_digit, company_name)
                values (?, now(), 'VERIFIED', '900123456', '7', 'Ferretería') returning id""", Long.class,
                account.getId());
        long category = jdbc.queryForObject(
                "insert into offer_categories (active, created_at, name) values (true, now(), ?) returning id",
                Long.class, "Categoría revocación " + System.nanoTime());
        categoryIds.add(category);
        for (int index = 0; index < activeJobs; index++) {
            jdbc.update("""
                    insert into job_offers (flagged_for_review, author_id, category_id, created_at, updated_at, version,
                        type, status, title, description, responsibilities, municipality)
                    values (false, ?, ?, now(), now(), 0, 'JOB', 'ACTIVE', 'Auxiliar', 'Descripción', 'Atender',
                        'Puerto Asís')""", account.getId(), category);
        }
        return new Company(account.getId(), verification);
    }

    private String verificationStatus(long id) {
        return jdbc.queryForObject("select status from company_verifications where id = ?", String.class, id);
    }

    private long count(String sql, Object argument) {
        return jdbc.queryForObject(sql, Long.class, argument);
    }
}
