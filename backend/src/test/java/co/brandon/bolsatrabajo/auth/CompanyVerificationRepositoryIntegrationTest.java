package co.brandon.bolsatrabajo.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.support.TransactionTemplate;

import co.brandon.bolsatrabajo.ApiContractIntegrationTest;
import co.brandon.bolsatrabajo.auth.application.CompanyVerificationService;
import co.brandon.bolsatrabajo.auth.domain.CompanyVerificationStatus;
import co.brandon.bolsatrabajo.auth.persistence.CompanyVerificationRepository;
import co.brandon.bolsatrabajo.auth.dto.CompanyVerificationResponse;

/**
 * Las consultas de verificaciones de empresa contra PostgreSQL real: el listado por estado y la lectura con bloqueo
 * de escritura que serializa la revocación. El estado siempre lleva valor.
 *
 * <p>La base se comparte con otras pruebas, así que las comprobaciones se limitan a las filas creadas aquí.
 */
class CompanyVerificationRepositoryIntegrationTest extends ApiContractIntegrationTest {
    @Autowired private CompanyVerificationRepository verifications;
    @Autowired private CompanyVerificationService service;
    @Autowired private TransactionTemplate transactions;

    @Test
    void theListingReturnsOnlyTheRequestedStatusForEachStatus() throws Exception {
        long pending = verification(accountId(verifiedAccount()), "PENDING");
        long verified = verification(accountId(verifiedAccount()), "VERIFIED");
        long rejected = verification(accountId(verifiedAccount()), "REJECTED");
        long revoked = verification(accountId(verifiedAccount()), "REVOKED");

        assertThat(idsOf(CompanyVerificationStatus.PENDING)).contains(pending).doesNotContain(verified, rejected, revoked);
        assertThat(idsOf(CompanyVerificationStatus.VERIFIED)).contains(verified).doesNotContain(pending, rejected, revoked);
        assertThat(idsOf(CompanyVerificationStatus.REJECTED)).contains(rejected).doesNotContain(pending, verified, revoked);
        assertThat(idsOf(CompanyVerificationStatus.REVOKED)).contains(revoked).doesNotContain(pending, verified, rejected);
    }

    @Test
    void theListingPaginatesInTheDatabaseAndKeepsTheOrder() throws Exception {
        long first = verification(accountId(verifiedAccount()), "VERIFIED");
        long second = verification(accountId(verifiedAccount()), "VERIFIED");
        long third = verification(accountId(verifiedAccount()), "VERIFIED");

        var page = service.byStatus(CompanyVerificationStatus.VERIFIED,
                PageRequest.of(0, 2, Sort.by("submittedAt").and(Sort.by("id"))));

        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getTotalElements()).isGreaterThanOrEqualTo(3);
        assertThat(page.getTotalPages()).isGreaterThanOrEqualTo(2);
        List<Long> all = service.byStatus(CompanyVerificationStatus.VERIFIED,
                PageRequest.of(0, 500, Sort.by("submittedAt").and(Sort.by("id")))).getContent().stream()
                .map(CompanyVerificationResponse::id).filter(id -> id == first || id == second || id == third).toList();
        assertThat(all).containsExactly(first, second, third);
    }

    @Test
    void theWriteLockQueryReturnsTheVerificationAndNothingForAnUnknownId() throws Exception {
        long verified = verification(accountId(verifiedAccount()), "VERIFIED");

        var found = transactions.execute(status -> verifications.findByIdForUpdate(verified));
        var missing = transactions.execute(status -> verifications.findByIdForUpdate(999_999_999L));

        assertThat(found).isPresent();
        assertThat(found.get().getStatus()).isEqualTo(CompanyVerificationStatus.VERIFIED);
        assertThat(missing).isEmpty();
    }

    // ---- datos --------------------------------------------------------------------------------------------

    private List<Long> idsOf(CompanyVerificationStatus status) {
        return service.byStatus(status, PageRequest.of(0, 500, Sort.by("submittedAt").and(Sort.by("id")))).getContent()
                .stream().map(CompanyVerificationResponse::id).toList();
    }

    private long accountId(String phone) {
        return jdbc.queryForObject("select id from user_accounts where phone = ?", Long.class, phone);
    }

    private long verification(long accountId, String status) {
        return jdbc.queryForObject("""
                insert into company_verifications (account_id, submitted_at, status, tax_id, check_digit, company_name)
                values (?, now(), ?, '900123456', '7', 'Ferretería') returning id""", Long.class, accountId, status);
    }
}
